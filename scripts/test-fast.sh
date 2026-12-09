#!/usr/bin/env bash
set -e
mvn -B -pl core test -Dmaven.test.redirectTestOutputToFile=true
