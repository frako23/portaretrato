/*
 * cargador: suspende o reanuda la carga en la Galaxy Tab 2 7.0 (chip Summit SMB136).
 *
 * El kernel de LineageOS 14.1 no expone ningún control de carga en /sys, pero sí /dev/i2c-N, así que
 * este programa (que corre como root, lanzado por la app) cambia UN solo registro del chip:
 *
 *   0x05 "Pin/Enable control"   0x08 = lo que escribe el kernel: manda el pin EN (carga normal)
 *                               0x04 = manda I2C y el bit de carga de 0x31 está en 0: carga suspendida
 *
 * Fuentes: drivers/power/smb136_charger.c y bat_manager.c (LineageOS/android_kernel_ti_omap4, cm-14.1)
 * y drivers/power/smb137b.c, chip hermano con el mismo mapa (PIN_CTRL_REG_CHG_OFF = 0x04).
 *
 * Protocolo por stdin/stdout, una línea por orden:
 *   E  estado      -> OK pin=08 cmd=8c ste=05 sth=01 soc=57 mv=3912 ma=410 temp=305 ac=1 usb=0
 *   P  parar carga -> OK pin=04 | ERR motivo
 *   C  cargar      -> OK pin=08 | ERR motivo
 *
 * Seguridad: si la app muere (EOF), deja de hablar LATIDO_MS o llega una señal, se restaura la carga
 * normal antes de salir. Además el kernel reescribe el registro al reconectar el cable y al arrancar.
 */
#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <poll.h>
#include <signal.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <sys/ioctl.h>
#include <linux/i2c.h>
#include <linux/i2c-dev.h>

#ifndef RAIZ
#define RAIZ ""            /* las pruebas compilan con otra raíz */
#endif
#ifndef LATIDO_MS
#define LATIDO_MS 90000
#endif

#define DIR_I2C   RAIZ "/sys/bus/i2c/devices"
#define DIR_PSY   RAIZ "/sys/class/power_supply"
#define CHIP      "smb136-charger"

#define REG_PIN   0x05
#define REG_CMD   0x31
#define REG_STE   0x36
#define REG_STH   0x39

#define PIN_NORMAL   0x08
#define PIN_APAGADA  0x04
#define CMD_CARGA_I2C 0x10  /* con este bit puesto, 0x04 en REG_PIN no suspendería la carga */

static int fd = -1;
static volatile sig_atomic_t terminar = 0;

static void al_terminar(int s) { (void)s; terminar = 1; }

/* ---------------- Archivos de /sys ---------------- */

static int leer_texto(const char *ruta, char *buf, size_t n)
{
    int f = open(ruta, O_RDONLY | O_CLOEXEC);
    if (f < 0) return -1;
    ssize_t r = read(f, buf, n - 1);
    close(f);
    if (r <= 0) return -1;
    buf[r] = 0;
    buf[strcspn(buf, "\r\n")] = 0;
    return 0;
}

/* Añade " clave=valor" solo si el dato se pudo leer; la app trata lo que falte como desconocido. */
static void agregar(char *out, size_t n, const char *clave, const char *archivo, int divisor)
{
    char ruta[160], txt[32], *fin;
    snprintf(ruta, sizeof ruta, DIR_PSY "/%s", archivo);
    if (leer_texto(ruta, txt, sizeof txt)) return;
    long v = strtol(txt, &fin, 10);
    if (fin == txt) return;
    size_t l = strlen(out);
    snprintf(out + l, n - l, " %s=%ld", clave, v / divisor);
}

/* ---------------- Chip SMB136 ---------------- */

/* Busca el dispositivo por nombre ("5-004d") para no escribir nunca en otro chip. */
static int buscar_chip(int *bus, int *dir)
{
    DIR *d = opendir(DIR_I2C);
    if (!d) return -1;
    struct dirent *e;
    int hallado = -1;
    while (hallado && (e = readdir(d))) {
        char ruta[320], nombre[64];
        if (sscanf(e->d_name, "%d-%x", bus, (unsigned *)dir) != 2) continue;
        snprintf(ruta, sizeof ruta, DIR_I2C "/%s/name", e->d_name);
        if (!leer_texto(ruta, nombre, sizeof nombre) && !strcmp(nombre, CHIP)) hallado = 0;
    }
    closedir(d);
    return hallado;
}

#ifndef CARGADOR_PRUEBA
static int abrir_chip(int bus, int dir)
{
    char ruta[32];
    snprintf(ruta, sizeof ruta, "/dev/i2c-%d", bus);
    fd = open(ruta, O_RDWR | O_CLOEXEC);
    if (fd < 0) return -1;
    /* FORCE porque la dirección ya la usa el driver del kernel; el bus serializa las transferencias. */
    return ioctl(fd, I2C_SLAVE_FORCE, (unsigned long)dir);
}

static int leer_reg(int reg)
{
    union i2c_smbus_data dato;
    struct i2c_smbus_ioctl_data a = { I2C_SMBUS_READ, (__u8)reg, I2C_SMBUS_BYTE_DATA, &dato };
    return ioctl(fd, I2C_SMBUS, &a) < 0 ? -1 : dato.byte;
}

static int escribir_reg(int reg, int valor)
{
    union i2c_smbus_data dato;
    dato.byte = (__u8)valor;
    struct i2c_smbus_ioctl_data a = { I2C_SMBUS_WRITE, (__u8)reg, I2C_SMBUS_BYTE_DATA, &dato };
    return ioctl(fd, I2C_SMBUS, &a) < 0 ? -1 : 0;
}
#else
/* En las pruebas el chip es un archivo de 256 bytes. */
static int abrir_chip(int bus, int dir)
{
    (void)bus; (void)dir;
    fd = open(RAIZ "/regs", O_RDWR | O_CLOEXEC);
    return fd < 0 ? -1 : 0;
}
static int leer_reg(int reg)
{
    unsigned char b;
    return pread(fd, &b, 1, reg) == 1 ? b : -1;
}
static int escribir_reg(int reg, int valor)
{
    unsigned char b = (unsigned char)valor;
    return pwrite(fd, &b, 1, reg) == 1 ? 0 : -1;
}
#endif

static int fijar_pin(int valor)
{
    for (int i = 0; i < 3; i++) {
        if (!escribir_reg(REG_PIN, valor) && leer_reg(REG_PIN) == valor) return 0;
        usleep(20000);
    }
    return -1;
}

/* Solo se toca el registro si tiene uno de los dos valores conocidos. */
static const char *cambiar(int valor)
{
    int pin = leer_reg(REG_PIN);
    if (pin < 0) return "lectura";
    if (pin == valor) return NULL;
    if (pin != PIN_NORMAL && pin != PIN_APAGADA) return "registro-desconocido";
    if (valor == PIN_APAGADA) {
        int cmd = leer_reg(REG_CMD);
        if (cmd < 0) return "lectura";
        if (cmd & CMD_CARGA_I2C) return "comando-desconocido";
    }
    if (!fijar_pin(valor)) return NULL;
    if (valor == PIN_APAGADA) fijar_pin(PIN_NORMAL);
    return "escritura";
}

/* ---------------- Órdenes ---------------- */

static int responder(const char *s)
{
    size_t n = strlen(s);
    while (n) {
        ssize_t w = write(STDOUT_FILENO, s, n);
        if (w < 0) { if (errno == EINTR && !terminar) continue; return -1; }
        s += w; n -= (size_t)w;
    }
    return 0;
}

static int atender(char orden)
{
    char out[256];
    const char *error = NULL;
    if (orden == 'E') {
        int pin = leer_reg(REG_PIN), cmd = leer_reg(REG_CMD), ste = leer_reg(REG_STE), sth = leer_reg(REG_STH);
        if (pin < 0 || cmd < 0 || ste < 0 || sth < 0) return responder("ERR lectura\n");
        snprintf(out, sizeof out, "OK pin=%02x cmd=%02x ste=%02x sth=%02x", pin, cmd, ste, sth);
        /* fg_read_soc es el medidor real; "capacity" dice 100 cuando el kernel cree que está llena */
        agregar(out, sizeof out, "soc", "battery/fg_read_soc", 1);
        agregar(out, sizeof out, "mv", "battery/batt_vol", 1000);
        agregar(out, sizeof out, "ma", "battery/current_avg", 1);
        agregar(out, sizeof out, "temp", "battery/batt_temp", 1);
        agregar(out, sizeof out, "ac", "ac/online", 1);
        agregar(out, sizeof out, "usb", "usb/online", 1);
        strncat(out, "\n", sizeof out - strlen(out) - 1);
        return responder(out);
    }
    if (orden == 'P') error = cambiar(PIN_APAGADA);
    else if (orden == 'C') error = cambiar(PIN_NORMAL);
    else error = "orden";
    if (error) snprintf(out, sizeof out, "ERR %s\n", error);
    else snprintf(out, sizeof out, "OK pin=%02x\n", orden == 'P' ? PIN_APAGADA : PIN_NORMAL);
    return responder(out);
}

int main(void)
{
    int bus = 0, dir = 0;
    if (buscar_chip(&bus, &dir)) { responder("ERR chip\n"); return 2; }
    if (abrir_chip(bus, dir)) { responder("ERR acceso\n"); return 3; }

    struct sigaction sa;
    memset(&sa, 0, sizeof sa);
    sa.sa_handler = al_terminar;   /* sin SA_RESTART: poll() vuelve con EINTR */
    sigaction(SIGTERM, &sa, NULL);
    sigaction(SIGINT, &sa, NULL);
    sigaction(SIGHUP, &sa, NULL);
    signal(SIGPIPE, SIG_IGN);

    int vivo = responder("OK cargador 1\n") == 0;
    struct pollfd p = { .fd = STDIN_FILENO, .events = POLLIN };
    while (vivo && !terminar) {
        int r = poll(&p, 1, LATIDO_MS);
        if (r < 0 && errno == EINTR) continue;
        if (r <= 0) break;                              /* sin latido */
        char buf[64];
        ssize_t n = read(STDIN_FILENO, buf, sizeof buf);
        if (n <= 0) break;                              /* la app se cerró */
        for (ssize_t i = 0; i < n && vivo; i++)
            if (buf[i] != '\n' && buf[i] != '\r') vivo = atender(buf[i]) == 0;
    }

    if (leer_reg(REG_PIN) == PIN_APAGADA) fijar_pin(PIN_NORMAL);
    return 0;
}
