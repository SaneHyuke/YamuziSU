cmake_minimum_required(VERSION 3.22.1)
project("yamuzi_bridge")

# YamuziSU Native Bridge — prctl supercall
# No external dependencies (libc + liblog only)

add_library(
    yamuzi_bridge
    SHARED
    yamuzi_bridge.cpp
)

find_library(log-lib log)

target_link_libraries(
    yamuzi_bridge
    ${log-lib}
)

target_compile_options(yamuzi_bridge PRIVATE -std=c++17 -Wall)
