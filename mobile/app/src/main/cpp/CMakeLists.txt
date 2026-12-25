cmake_minimum_required(VERSION 3.22.1)
project(mp3jni C CXX)

# 把 LAME 静态库接进来（build.gradle.kts 里开了 prefab + 依赖）
find_package(lame REQUIRED CONFIG)

add_library(mp3jni SHARED mp3_jni.cpp)
target_link_libraries(mp3jni lame::libmp3lame.a log)
