cmake_minimum_required(VERSION 3.22.1)
project("quickproxy_bridge")

add_library(
    quickproxy_bridge
    SHARED
    native-lib.cpp
)

find_library(log-lib log)

target_link_libraries(
    quickproxy_bridge
    ${log-lib}
    dl
)
