#!/bin/sh
set -eu
base=$(CDPATH='' cd "$(dirname "$0")" && pwd)
if [ ! -f "$base/gradle/wrapper/gradle-wrapper.jar" ]; then python3 "$base/bootstrap.py"; fi
exec "${JAVA_HOME:+$JAVA_HOME/bin/}java" -classpath "$base/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@"
