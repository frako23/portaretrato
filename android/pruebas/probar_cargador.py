#!/usr/bin/env python3
"""Prueba jni/cargador.c contra un chip simulado (un archivo de 256 bytes). Necesita Linux con gcc:

  docker run --rm -v "$PWD:/w:ro" node:24 python3 /w/pruebas/probar_cargador.py      (desde android/)
"""
import os, pathlib, signal, subprocess, tempfile, time, unittest

FUENTE = pathlib.Path(__file__).resolve().parent.parent / 'app/src/main/jni/cargador.c'
PIN, CMD = 0x05, 0x31


class Cargador(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.dir_bin = tempfile.TemporaryDirectory()
        cls.addClassCleanup(cls.dir_bin.cleanup)
        cls.bin = pathlib.Path(cls.dir_bin.name) / 'cargador'
        subprocess.run(['gcc', '-std=gnu11', '-Wall', '-Wextra', '-Werror', '-O2', '-DCARGADOR_PRUEBA',
                        '-DLATIDO_MS=1500', '-DRAIZ="."', '-o', cls.bin, FUENTE], check=True)

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.raiz = pathlib.Path(self.tmp.name)
        i2c = self.raiz / 'sys/bus/i2c/devices'
        self.poner(i2c / 'i2c-5/name', 'i2c-gpio5')
        self.poner(i2c / '7-0036/name', 'max17042')
        self.poner(i2c / '5-004d/name', 'smb136-charger')
        psy = self.raiz / 'sys/class/power_supply'
        for ruta, v in {'battery/fg_read_soc': 57, 'battery/batt_vol': 3912000, 'battery/current_avg': -412,
                        'battery/batt_temp': 305, 'ac/online': 1, 'usb/online': 0}.items():
            self.poner(psy / ruta, v)
        self.regs = self.raiz / 'regs'
        self.regs.write_bytes(bytes(256))
        self.reg(PIN, 0x08)
        self.reg(CMD, 0x8c)
        self.p = None

    def tearDown(self):
        if self.p:
            self.p.kill()
            self.p.wait()
            self.p.stdin.close()
            self.p.stdout.close()
        self.tmp.cleanup()

    @staticmethod
    def poner(ruta, v):
        ruta.parent.mkdir(parents=True, exist_ok=True)
        ruta.write_text(f'{v}\n')

    def reg(self, n, v=None):
        with open(self.regs, 'r+b') as f:
            f.seek(n)
            if v is None:
                return f.read(1)[0]
            f.write(bytes([v]))

    def abrir(self):
        self.p = subprocess.Popen([self.bin], stdin=subprocess.PIPE, stdout=subprocess.PIPE, text=True,
                                  bufsize=1, cwd=self.raiz)
        return self.p.stdout.readline().strip()

    def pedir(self, o):
        self.p.stdin.write(o + '\n')
        return self.p.stdout.readline().strip()

    def suspendida(self):
        self.assertEqual(self.abrir(), 'OK cargador 1')
        self.assertEqual(self.pedir('P'), 'OK pin=04')
        self.assertEqual(self.reg(PIN), 0x04)

    def test_estado(self):
        self.abrir()
        self.assertEqual(self.pedir('E'),
                         'OK pin=08 cmd=8c ste=00 sth=00 soc=57 mv=3912 ma=-412 temp=305 ac=1 usb=0')

    def test_dato_ilegible_se_omite(self):
        (self.raiz / 'sys/class/power_supply/battery/batt_temp').unlink()
        self.abrir()
        self.assertNotIn('temp', self.pedir('E'))

    def test_abrir_no_cambia_nada_y_solo_toca_un_registro(self):
        antes = self.regs.read_bytes()
        self.suspendida()
        self.assertEqual(self.pedir('C'), 'OK pin=08')
        self.assertEqual(self.regs.read_bytes(), antes)

    def test_restaura_si_la_app_muere(self):
        self.suspendida()
        self.p.stdin.close()
        self.assertEqual(self.p.wait(1), 0)
        self.assertEqual(self.reg(PIN), 0x08)
        self.p.stdin = open(os.devnull)

    def test_restaura_si_la_app_se_cuelga(self):
        self.suspendida()
        self.assertEqual(self.p.wait(4), 0)
        self.assertEqual(self.reg(PIN), 0x08)

    def test_el_latido_mantiene_la_suspension(self):
        self.suspendida()
        for _ in range(4):
            time.sleep(0.8)
            self.assertIn('pin=04', self.pedir('E'))

    def test_restaura_con_senales(self):
        for s in (signal.SIGTERM, signal.SIGHUP, signal.SIGINT):
            with self.subTest(s):
                self.suspendida()
                self.p.send_signal(s)
                self.assertEqual(self.p.wait(1), 0)
                self.assertEqual(self.reg(PIN), 0x08)
                self.p.stdin.close()
                self.p.stdout.close()

    def test_registro_desconocido_no_se_toca(self):
        self.reg(PIN, 0x0c)
        self.abrir()
        for o in 'PC':
            self.assertEqual(self.pedir(o), 'ERR registro-desconocido')
        self.p.stdin.close()
        self.p.wait(1)
        self.assertEqual(self.reg(PIN), 0x0c)
        self.p.stdin = open(os.devnull)

    def test_no_suspende_si_el_bit_de_carga_i2c_esta_puesto(self):
        self.reg(CMD, 0x9c)
        self.abrir()
        self.assertEqual(self.pedir('P'), 'ERR comando-desconocido')
        self.assertEqual(self.reg(PIN), 0x08)

    def test_otro_chip(self):
        self.poner(self.raiz / 'sys/bus/i2c/devices/5-004d/name', 'smb347-charger')
        self.assertEqual(self.abrir(), 'ERR chip')
        self.assertEqual(self.p.wait(1), 2)

    def test_orden_invalida(self):
        self.abrir()
        self.assertEqual(self.pedir('X'), 'ERR orden')


if __name__ == '__main__':
    unittest.main(verbosity=2)
