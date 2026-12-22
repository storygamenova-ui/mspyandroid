#!/bin/sh
GRADLE_APP_NAME=gradlew
APP_BASE_NAME="${0##*/}"
APP_HOME="$(cd "$(dirname "$0")" && pwd -P)"
exec "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" "$@"