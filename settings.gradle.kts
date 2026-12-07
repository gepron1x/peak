rootProject.name = "peak"
plugins {
    java
    checkstyle
}

checkstyle {
    toolVersion = "12.3.0"
    isIgnoreFailures = false
    maxErrors = 0
    maxWarnings = Int.MAX_VALUE
}