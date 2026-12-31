cmake_minimum_required(VERSION 3.22)
project(cargador C)

add_executable(cargador cargador.c)
target_compile_options(cargador PRIVATE -std=gnu11 -Wall -Wextra -Werror)
# Es un ejecutable, pero con nombre "lib*.so" el instalador de Android lo extrae con permiso de ejecución.
set_target_properties(cargador PROPERTIES OUTPUT_NAME "libcargador.so")
