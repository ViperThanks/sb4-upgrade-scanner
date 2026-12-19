#!/bin/bash
# Local start script. The JVM options below were tuned on JDK 8 and copied forward ever since.
set -euo pipefail

APP_JAR="${APP_JAR:-target/legacy-billing-service-1.4.0-SNAPSHOT.jar}"

# CMS and PermGen tuning from the JDK 8 era
JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:+CMSParallelRemarkEnabled -XX:PermSize=128m -XX:MaxPermSize=256m -XX:+AggressiveOpts"
# GC and class-loading logging in the legacy format
JAVA_OPTS="$JAVA_OPTS -XX:+PrintGCDetails -XX:+PrintGCDateStamps -XX:+PrintGCTimeStamps -XX:+TraceClassLoading"
# Container support as written for JDK 8u191; the heap is fixed instead of following the cgroup limit
JAVA_OPTS="$JAVA_OPTS -XX:+UnlockExperimentalVMOptions -XX:+UseCGroupMemoryLimitForHeap -Xms512m -Xmx512m"
# Locking tweak and OOM diagnostics
JAVA_OPTS="$JAVA_OPTS -XX:+UseBiasedLocking -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/tmp"

exec java $JAVA_OPTS -jar "$APP_JAR"
