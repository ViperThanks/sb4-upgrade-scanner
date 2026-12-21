# Findings — samples/jdk8-legacy-service

Sorted P0 → P1 → P2, then rule, file and line. Rule metadata (remediation, recipe) is repeated on every card.

### F-00001 · JDK-001 · P0 · jdk · `src/main/resources/META-INF/spring.factories:1`

```java
org.springframework.boot.autoconfigure.EnableAutoConfiguration=\
```

**Message.** spring.factories auto-configuration registration was removed in Boot 3.0 (deprecated since 2.7): the 2 class(es) listed here are never loaded, so their beans are silently missing at runtime — list them in META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports

**Remediation.** Move every listed class to META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports (one fully qualified name per line) and delete the EnableAutoConfiguration key from spring.factories. The other keys (ApplicationListener, EnvironmentPostProcessor, ...) stay.

**Automation.** `org.openrewrite.java.spring.boot3.UpgradeSpringBoot_3_0` · **Effort.** 0.5 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00002 · JDK-002 · P0 · jdk · `Dockerfile:8`

```java
ENV JAVA_OPTS="-Xmx768m -XX:+UseConcMarkSweepGC -XX:MaxPermSize=256m"
```

**Message.** -XX:+UseConcMarkSweepGC was removed in JDK 14 (JEP 363): JDK 21/25 refuses to start with 'Unrecognized VM option UseConcMarkSweepGC', so the container crash-loops; use -XX:+UseG1GC (default) or -XX:+UseZGC

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00003 · JDK-002 · P0 · jdk · `Dockerfile:8`

```java
ENV JAVA_OPTS="-Xmx768m -XX:+UseConcMarkSweepGC -XX:MaxPermSize=256m"
```

**Message.** -XX:MaxPermSize=256m was removed in JDK 8 (JEP 122): JDK 21/25 refuses to start with 'Unrecognized VM option MaxPermSize', so the container crash-loops; use -XX:MaxMetaspaceSize

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00004 · JDK-002 · P0 · jdk · `Procfile:1`

```java
web: java -XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:MaxPermSize=256m -Xmx512m -Djava.security.egd=file:/dev/./urandom -jar target/legacy…
```

**Message.** -XX:+UseConcMarkSweepGC was removed in JDK 14 (JEP 363): JDK 21/25 refuses to start with 'Unrecognized VM option UseConcMarkSweepGC', so the container crash-loops; use -XX:+UseG1GC (default) or -XX:+UseZGC

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00005 · JDK-002 · P0 · jdk · `Procfile:1`

```java
web: java -XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:MaxPermSize=256m -Xmx512m -Djava.security.egd=file:/dev/./urandom -jar target/legacy…
```

**Message.** -XX:+UseParNewGC was removed in JDK 14 (JEP 363): JDK 21/25 refuses to start with 'Unrecognized VM option UseParNewGC', so the container crash-loops; use none (G1, ZGC and Parallel need no ParNew flag)

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00006 · JDK-002 · P0 · jdk · `Procfile:1`

```java
web: java -XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:MaxPermSize=256m -Xmx512m -Djava.security.egd=file:/dev/./urandom -jar target/legacy…
```

**Message.** -XX:MaxPermSize=256m was removed in JDK 8 (JEP 122): JDK 21/25 refuses to start with 'Unrecognized VM option MaxPermSize', so the container crash-loops; use -XX:MaxMetaspaceSize

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00007 · JDK-002 · P0 · jdk · `start.sh:8`

```java
JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:+CMSParallelRemarkEnabled -XX:PermSize=128m -XX:MaxPermSize=256m -XX:+AggressiveOpt…
```

**Message.** -XX:+AggressiveOpts was removed in JDK 11: JDK 21/25 refuses to start with 'Unrecognized VM option AggressiveOpts', so the container crash-loops; use none (its optimisations became defaults)

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00008 · JDK-002 · P0 · jdk · `start.sh:8`

```java
JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:+CMSParallelRemarkEnabled -XX:PermSize=128m -XX:MaxPermSize=256m -XX:+AggressiveOpt…
```

**Message.** -XX:+CMSParallelRemarkEnabled was removed in JDK 14 (JEP 363): JDK 21/25 refuses to start with 'Unrecognized VM option CMSParallelRemarkEnabled', so the container crash-loops; use -XX:+UseG1GC (default) or -XX:+UseZGC

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00009 · JDK-002 · P0 · jdk · `start.sh:8`

```java
JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:+CMSParallelRemarkEnabled -XX:PermSize=128m -XX:MaxPermSize=256m -XX:+AggressiveOpt…
```

**Message.** -XX:+UseConcMarkSweepGC was removed in JDK 14 (JEP 363): JDK 21/25 refuses to start with 'Unrecognized VM option UseConcMarkSweepGC', so the container crash-loops; use -XX:+UseG1GC (default) or -XX:+UseZGC

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00010 · JDK-002 · P0 · jdk · `start.sh:8`

```java
JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:+CMSParallelRemarkEnabled -XX:PermSize=128m -XX:MaxPermSize=256m -XX:+AggressiveOpt…
```

**Message.** -XX:+UseParNewGC was removed in JDK 14 (JEP 363): JDK 21/25 refuses to start with 'Unrecognized VM option UseParNewGC', so the container crash-loops; use none (G1, ZGC and Parallel need no ParNew flag)

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00011 · JDK-002 · P0 · jdk · `start.sh:8`

```java
JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:+CMSParallelRemarkEnabled -XX:PermSize=128m -XX:MaxPermSize=256m -XX:+AggressiveOpt…
```

**Message.** -XX:MaxPermSize=256m was removed in JDK 8 (JEP 122): JDK 21/25 refuses to start with 'Unrecognized VM option MaxPermSize', so the container crash-loops; use -XX:MaxMetaspaceSize

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00012 · JDK-002 · P0 · jdk · `start.sh:8`

```java
JAVA_OPTS="-XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:+CMSParallelRemarkEnabled -XX:PermSize=128m -XX:MaxPermSize=256m -XX:+AggressiveOpt…
```

**Message.** -XX:PermSize=128m was removed in JDK 8 (JEP 122): JDK 21/25 refuses to start with 'Unrecognized VM option PermSize', so the container crash-loops; use -XX:MaxMetaspaceSize

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00013 · JDK-002 · P0 · jdk · `start.sh:10`

```java
JAVA_OPTS="$JAVA_OPTS -XX:+PrintGCDetails -XX:+PrintGCDateStamps -XX:+PrintGCTimeStamps -XX:+TraceClassLoading"
```

**Message.** -XX:+PrintGCDateStamps was removed in JDK 9 (JEP 158): JDK 21/25 refuses to start with 'Unrecognized VM option PrintGCDateStamps', so the container crash-loops; use -Xlog:gc* with the time decorator

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00014 · JDK-002 · P0 · jdk · `start.sh:10`

```java
JAVA_OPTS="$JAVA_OPTS -XX:+PrintGCDetails -XX:+PrintGCDateStamps -XX:+PrintGCTimeStamps -XX:+TraceClassLoading"
```

**Message.** -XX:+PrintGCTimeStamps was removed in JDK 9 (JEP 158): JDK 21/25 refuses to start with 'Unrecognized VM option PrintGCTimeStamps', so the container crash-loops; use -Xlog:gc* with the uptime decorator

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00015 · JDK-002 · P0 · jdk · `start.sh:10`

```java
JAVA_OPTS="$JAVA_OPTS -XX:+PrintGCDetails -XX:+PrintGCDateStamps -XX:+PrintGCTimeStamps -XX:+TraceClassLoading"
```

**Message.** -XX:+TraceClassLoading was removed in JDK 9 (JEP 158): JDK 21/25 refuses to start with 'Unrecognized VM option TraceClassLoading', so the container crash-loops; use -Xlog:class+load=info

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00016 · JDK-002 · P0 · jdk · `start.sh:14`

```java
JAVA_OPTS="$JAVA_OPTS -XX:+UseBiasedLocking -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/tmp"
```

**Message.** -XX:+UseBiasedLocking was removed in JDK 18 (JEP 374): JDK 21/25 refuses to start with 'Unrecognized VM option UseBiasedLocking', so the container crash-loops; use none (biased locking is disabled since JDK 15)

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00017 · JDK-003 · P0 · jdk · `pom.xml:51`

```java
<dependency>
```

**Message.** javax.xml.bind:jaxb-api:2.2.11 — 2.2.11 predates the JDK 11-compatible 2.3 line; Java EE JAXB API: the JDK stopped shipping JAXB in 11 (JEP 320), so this jar needs a matching runtime (org.glassfish.jaxb:jaxb-runtime 2.3+) or the first marshal call fails with 'Implementation of JAXB-API has not been found'; for Boot 3/4 switch to jakarta.xml.bind:jakarta.xml.bind-api

**Remediation.** Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.4 h · **Ref.** https://openjdk.org/jeps/320

### F-00018 · JDK-003 · P0 · jdk · `src/main/java/com/example/billing/model/Invoice.java:3`

```java
import javax.xml.bind.JAXBContext;
```

**Message.** javax.xml.bind.* — JAXB left the JDK in 11 (JEP 320) — add jakarta.xml.bind:jakarta.xml.bind-api and switch the import to jakarta.xml.bind

**Remediation.** Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.4 h · **Ref.** https://openjdk.org/jeps/320

### F-00019 · JDK-003 · P0 · jdk · `src/main/java/com/example/billing/model/Invoice.java:4`

```java
import javax.xml.bind.JAXBException;
```

**Message.** javax.xml.bind.* — JAXB left the JDK in 11 (JEP 320) — add jakarta.xml.bind:jakarta.xml.bind-api and switch the import to jakarta.xml.bind

**Remediation.** Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.4 h · **Ref.** https://openjdk.org/jeps/320

### F-00020 · JDK-003 · P0 · jdk · `src/main/java/com/example/billing/model/Invoice.java:5`

```java
import javax.xml.bind.annotation.XmlElement;
```

**Message.** javax.xml.bind.* — JAXB left the JDK in 11 (JEP 320) — add jakarta.xml.bind:jakarta.xml.bind-api and switch the import to jakarta.xml.bind

**Remediation.** Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.4 h · **Ref.** https://openjdk.org/jeps/320

### F-00021 · JDK-003 · P0 · jdk · `src/main/java/com/example/billing/model/Invoice.java:6`

```java
import javax.xml.bind.annotation.XmlRootElement;
```

**Message.** javax.xml.bind.* — JAXB left the JDK in 11 (JEP 320) — add jakarta.xml.bind:jakarta.xml.bind-api and switch the import to jakarta.xml.bind

**Remediation.** Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.4 h · **Ref.** https://openjdk.org/jeps/320

### F-00022 · JDK-003 · P0 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:5`

```java
import sun.misc.BASE64Encoder;
```

**Message.** sun.misc.BASE64Encoder — never a supported API and gone since JDK 9 — use java.util.Base64.getEncoder()

**Remediation.** Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.4 h · **Ref.** https://openjdk.org/jeps/320

### F-00023 · JDK-004 · P0 · jdk · `src/main/java/com/example/billing/security/LegacyPolicyEnforcer.java:3`

```java
import java.security.AccessController;
```

**Message.** AccessController is terminally deprecated (JEP 411) and a no-op once a SecurityManager cannot be installed (JEP 486, JDK 24): code relying on it for privilege separation silently runs unprivileged — delete the privileged block or move to a real sandbox

**Remediation.** Remove the SecurityManager, Policy and AccessController.doPrivileged code: JDK 24+ throws UnsupportedOperationException from System.setSecurityManager and doPrivileged no longer restricts anything. Replace Thread.stop/suspend/resume with interrupt() and cooperative cancellation (suspend/resume are compile errors on 21/25, stop() throws at runtime).

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/411

### F-00024 · JDK-004 · P0 · jdk · `src/main/java/com/example/billing/security/LegacyPolicyEnforcer.java:4`

```java
import java.security.PrivilegedAction;
```

**Message.** PrivilegedAction is terminally deprecated (JEP 411) and a no-op once a SecurityManager cannot be installed (JEP 486, JDK 24): code relying on it for privilege separation silently runs unprivileged — delete the privileged block or move to a real sandbox

**Remediation.** Remove the SecurityManager, Policy and AccessController.doPrivileged code: JDK 24+ throws UnsupportedOperationException from System.setSecurityManager and doPrivileged no longer restricts anything. Replace Thread.stop/suspend/resume with interrupt() and cooperative cancellation (suspend/resume are compile errors on 21/25, stop() throws at runtime).

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/411

### F-00025 · JDK-004 · P0 · jdk · `src/main/java/com/example/billing/security/LegacyPolicyEnforcer.java:10`

```java
SecurityManager security = System.getSecurityManager();
```

**Message.** SecurityManager is terminally deprecated (JEP 411) and permanently disabled in JDK 24 (JEP 486): System.setSecurityManager throws UnsupportedOperationException and getSecurityManager() always returns null — remove the check and the policy code

**Remediation.** Remove the SecurityManager, Policy and AccessController.doPrivileged code: JDK 24+ throws UnsupportedOperationException from System.setSecurityManager and doPrivileged no longer restricts anything. Replace Thread.stop/suspend/resume with interrupt() and cooperative cancellation (suspend/resume are compile errors on 21/25, stop() throws at runtime).

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/411

### F-00026 · JDK-004 · P0 · jdk · `src/main/java/com/example/billing/security/LegacyPolicyEnforcer.java:15`

```java
return AccessController.doPrivileged((PrivilegedAction<String>) () -> System.getProperty("user.home"));
```

**Message.** AccessController is terminally deprecated (JEP 411) and a no-op once a SecurityManager cannot be installed (JEP 486, JDK 24): code relying on it for privilege separation silently runs unprivileged — delete the privileged block or move to a real sandbox

**Remediation.** Remove the SecurityManager, Policy and AccessController.doPrivileged code: JDK 24+ throws UnsupportedOperationException from System.setSecurityManager and doPrivileged no longer restricts anything. Replace Thread.stop/suspend/resume with interrupt() and cooperative cancellation (suspend/resume are compile errors on 21/25, stop() throws at runtime).

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/411

### F-00027 · JDK-004 · P0 · jdk · `src/main/java/com/example/billing/security/LegacyPolicyEnforcer.java:19`

```java
worker.stop();
```

**Message.** Thread.stop() throws UnsupportedOperationException since JDK 19 (JEP 411) and stop(Throwable) is gone — signal cancellation with interrupt() and cooperative checks instead of forcing the thread to die

**Remediation.** Remove the SecurityManager, Policy and AccessController.doPrivileged code: JDK 24+ throws UnsupportedOperationException from System.setSecurityManager and doPrivileged no longer restricts anything. Replace Thread.stop/suspend/resume with interrupt() and cooperative cancellation (suspend/resume are compile errors on 21/25, stop() throws at runtime).

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/411

### F-00028 · JDK-004 · P0 · jdk · `src/main/java/com/example/billing/security/LegacyPolicyEnforcer.java:23`

```java
worker.suspend();
```

**Message.** Thread.suspend() was removed in JDK 20 (JEP 411) — compile error on JDK 21/25; replace the suspend/resume pair with a lock, latch or BlockingQueue handshake

**Remediation.** Remove the SecurityManager, Policy and AccessController.doPrivileged code: JDK 24+ throws UnsupportedOperationException from System.setSecurityManager and doPrivileged no longer restricts anything. Replace Thread.stop/suspend/resume with interrupt() and cooperative cancellation (suspend/resume are compile errors on 21/25, stop() throws at runtime).

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/411

### F-00029 · JDK-004 · P0 · jdk · `src/main/java/com/example/billing/security/LegacyPolicyEnforcer.java:27`

```java
worker.resume();
```

**Message.** Thread.resume() was removed in JDK 20 (JEP 411) — compile error on JDK 21/25; replace the suspend/resume pair with a lock, latch or BlockingQueue handshake

**Remediation.** Remove the SecurityManager, Policy and AccessController.doPrivileged code: JDK 24+ throws UnsupportedOperationException from System.setSecurityManager and doPrivileged no longer restricts anything. Replace Thread.stop/suspend/resume with interrupt() and cooperative cancellation (suspend/resume are compile errors on 21/25, stop() throws at runtime).

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/411

### F-00030 · JDK-005 · P0 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:4`

```java
import sun.misc.Unsafe;
```

**Message.** sun.misc.Unsafe — sun.misc.Unsafe memory-access methods are deprecated for removal (JEP 471, JDK 23) and print a terminal warning on first use in JDK 24+ (JEP 498); offsets taken from JDK 8 field layouts (String.value, ArrayList.elementData) silently point at the wrong fields on 21/25 — use VarHandle (JEP 456) or the FFM API (JEP 454)

**Remediation.** Replace field offsets and off-heap access with VarHandle (JEP 456) or the FFM API (JEP 454); for library code upgrade the library instead of patching it. Run the service with -XX:+WarnUnsafeMemoryAccess=false only as a short-term bridge, never as the fix.

**Automation.** manual · **Effort.** 1.0 h · **Ref.** https://openjdk.org/jeps/471

### F-00031 · JDK-005 · P0 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:48`

```java
return UNSAFE.objectFieldOffset(f);
```

**Message.** .objectFieldOffset( — sun.misc.Unsafe memory-access methods are deprecated for removal (JEP 471, JDK 23) and print a terminal warning on first use in JDK 24+ (JEP 498); offsets taken from JDK 8 field layouts (String.value, ArrayList.elementData) silently point at the wrong fields on 21/25 — use VarHandle (JEP 456) or the FFM API (JEP 454)

**Remediation.** Replace field offsets and off-heap access with VarHandle (JEP 456) or the FFM API (JEP 454); for library code upgrade the library instead of patching it. Run the service with -XX:+WarnUnsafeMemoryAccess=false only as a short-term bridge, never as the fix.

**Automation.** manual · **Effort.** 1.0 h · **Ref.** https://openjdk.org/jeps/471

### F-00032 · JDK-005 · P0 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:53`

```java
Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
```

**Message.** theUnsafe — sun.misc.Unsafe memory-access methods are deprecated for removal (JEP 471, JDK 23) and print a terminal warning on first use in JDK 24+ (JEP 498); offsets taken from JDK 8 field layouts (String.value, ArrayList.elementData) silently point at the wrong fields on 21/25 — use VarHandle (JEP 456) or the FFM API (JEP 454)

**Remediation.** Replace field offsets and off-heap access with VarHandle (JEP 456) or the FFM API (JEP 454); for library code upgrade the library instead of patching it. Run the service with -XX:+WarnUnsafeMemoryAccess=false only as a short-term bridge, never as the fix.

**Automation.** manual · **Effort.** 1.0 h · **Ref.** https://openjdk.org/jeps/471

### F-00033 · JDK-005 · P0 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:54`

```java
theUnsafe.setAccessible(true);
```

**Message.** theUnsafe — sun.misc.Unsafe memory-access methods are deprecated for removal (JEP 471, JDK 23) and print a terminal warning on first use in JDK 24+ (JEP 498); offsets taken from JDK 8 field layouts (String.value, ArrayList.elementData) silently point at the wrong fields on 21/25 — use VarHandle (JEP 456) or the FFM API (JEP 454)

**Remediation.** Replace field offsets and off-heap access with VarHandle (JEP 456) or the FFM API (JEP 454); for library code upgrade the library instead of patching it. Run the service with -XX:+WarnUnsafeMemoryAccess=false only as a short-term bridge, never as the fix.

**Automation.** manual · **Effort.** 1.0 h · **Ref.** https://openjdk.org/jeps/471

### F-00034 · JDK-005 · P0 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:55`

```java
return (Unsafe) theUnsafe.get(null);
```

**Message.** theUnsafe — sun.misc.Unsafe memory-access methods are deprecated for removal (JEP 471, JDK 23) and print a terminal warning on first use in JDK 24+ (JEP 498); offsets taken from JDK 8 field layouts (String.value, ArrayList.elementData) silently point at the wrong fields on 21/25 — use VarHandle (JEP 456) or the FFM API (JEP 454)

**Remediation.** Replace field offsets and off-heap access with VarHandle (JEP 456) or the FFM API (JEP 454); for library code upgrade the library instead of patching it. Run the service with -XX:+WarnUnsafeMemoryAccess=false only as a short-term bridge, never as the fix.

**Automation.** manual · **Effort.** 1.0 h · **Ref.** https://openjdk.org/jeps/471

### F-00035 · JDK-009 · P0 · jdk · `pom.xml:40`

```java
<dependency>
```

**Message.** org.projectlombok:lombok:1.18.20 — Lombok hooks javac internals: versions before 1.18.30 fail on JDK 21 (NoSuchFieldError on JCImport, 'Unable to load class file') — set lombok.version to 1.18.30 or later

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00036 · JDK-009 · P0 · jdk · `pom.xml:46`

```java
<dependency>
```

**Message.** com.alibaba:fastjson:1.2.83 — fastjson 1.x is out of maintenance and its Unsafe/ASM paths choke on JDK 21 class files (major 65) — move to com.alibaba.fastjson2:fastjson2

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00037 · JDK-009 · P0 · jdk · `pom.xml:72`

```java
<dependency>
```

**Message.** com.esotericsoftware:kryo:5.2.1 — Kryo 5.4 is the first release that supports JDK 21 (Unsafe access paths and record support fixed); older releases fail with IllegalAccessError or corrupt data on 17+ — upgrade to 5.4 or later

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00038 · JDK-009 · P0 · jdk · `pom.xml:77`

```java
<dependency>
```

**Message.** cglib:cglib:3.3.0 — the standalone CGLIB library is dead (3.3.0, 2019) and embeds an ASM release that cannot read JDK 17+ class files; Spring 6+/Boot 3 ship their own repackaged cglib — remove it or switch to Byte Buddy

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00039 · JDK-009 · P0 · jdk · `pom.xml:82`

```java
<dependency>
```

**Message.** org.ow2.asm:asm:7.1 — ASM 9.5 is the first release that parses Java 21 class files (major 65); older versions throw 'Unsupported class file major version 65' at runtime — upgrade to 9.6 or later

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00040 · JDK-009 · P0 · jdk · `pom.xml:87`

```java
<dependency>
```

**Message.** org.javassist:javassist:3.28.0-GA — Javassist 3.29 added Java 21 class file support; older versions throw IOException 'invalid constant type' or 'unsupported major version' on JDK 21+ — upgrade to 3.29.0-GA or later

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00041 · JDK-009 · P0 · jdk · `pom.xml:93`

```java
<dependency>
```

**Message.** org.codehaus.groovy:groovy:3.0.9 — Groovy 3.x predates JDK 17: its class reader rejects class files above major 60 and its metaclass caching breaks on 21 — upgrade to Groovy 4.0.x

**Remediation.** Bump each library to the stated minimum (or replace it) before the JDK 21 build: these libraries read or generate class files, so the failure is a NoSuchFieldError/UnsupportedClassVersionError at build or first use, not a compile error in your code. Check transitive versions with `mvn dependency:tree` after the bump.

**Automation.** `org.openrewrite.maven.UpgradeDependencyVersion` · **Effort.** 0.5 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00042 · JDK-012 · P0 · jdk · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:7`

```java
import javax.annotation.PostConstruct;
```

**Message.** javax.annotation.PostConstruct: Boot 3+ processes only jakarta.annotation.PostConstruct — the javax variant compiles but the lifecycle callback is never invoked; switch the import to jakarta.annotation.PostConstruct

**Remediation.** Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) or Spring's own @Nullable.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.2 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00043 · JDK-012 · P0 · jdk · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:8`

```java
import javax.annotation.PreDestroy;
```

**Message.** javax.annotation.PreDestroy: Boot 3+ processes only jakarta.annotation.PreDestroy — the javax variant compiles but the lifecycle callback is never invoked; switch the import to jakarta.annotation.PreDestroy

**Remediation.** Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) or Spring's own @Nullable.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.2 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00044 · JDK-012 · P0 · jdk · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:9`

```java
import javax.annotation.Resource;
```

**Message.** javax.annotation.Resource: Boot 3+ injects only jakarta.annotation.Resource — javax @Resource fields stay null at runtime; switch the import to jakarta.annotation.Resource

**Remediation.** Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) or Spring's own @Nullable.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.2 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00045 · JDK-013 · P0 · jdk · `start.sh:12`

```java
JAVA_OPTS="$JAVA_OPTS -XX:+UnlockExperimentalVMOptions -XX:+UseCGroupMemoryLimitForHeap -Xms512m -Xmx512m"
```

**Message.** -XX:+UseCGroupMemoryLimitForHeap was obsoleted in JDK 13 (container awareness is automatic since JDK 10): JDK 21/25 refuses to start with 'Unrecognized VM option', so the pod crash-loops — delete it and size the heap with -XX:MaxRAMPercentage

**Remediation.** Drop UseCGroupMemoryLimitForHeap (cgroup limits are honoured automatically since JDK 10). Replace a fixed -Xmx with -XX:MaxRAMPercentage=75.0 so the heap follows the container memory limit; keep -Xms unset unless the workload needs it.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00046 · SB4-015 · P0 · testing · `src/test/java/com/example/billing/service/InvoiceServiceTest.java:8`

```java
import org.springframework.boot.test.mock.mockito.MockBean;
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00047 · SB4-015 · P0 · testing · `src/test/java/com/example/billing/service/InvoiceServiceTest.java:15`

```java
@MockBean
```

**Message.** @MockBean was removed in Spring Boot 4; use @MockitoBean

**Remediation.** Replace with @MockitoBean (org.springframework.test.context.bean.override.mockito). name= maps to @MockitoBean(name=...); answer=/reset= semantics differ — use @MockitoBean with Mockito answers or reset attributes.

**Automation.** `io.quietstack.sb4recipes.sb4-mockito-bean` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00048 · JDK-002 · P1 · jdk · `deploy/k8s/deployment.yaml:32`

```java
value: "-XX:+PrintGCDetails -XX:+UseZGC -Xmx1g"
```

**Message.** -XX:+PrintGCDetails was removed in JDK 9 (JEP 158): JDK 21/25 only keeps a deprecated alias that emits -Xlog:gc*:file=gc.log:time,uptime,level,tags unified logging instead of the legacy format, so GC log parsers and alerts keyed on the old lines stop working; use -Xlog:gc*:file=gc.log:time,uptime,level,tags

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00049 · JDK-002 · P1 · jdk · `start.sh:10`

```java
JAVA_OPTS="$JAVA_OPTS -XX:+PrintGCDetails -XX:+PrintGCDateStamps -XX:+PrintGCTimeStamps -XX:+TraceClassLoading"
```

**Message.** -XX:+PrintGCDetails was removed in JDK 9 (JEP 158): JDK 21/25 only keeps a deprecated alias that emits -Xlog:gc*:file=gc.log:time,uptime,level,tags unified logging instead of the legacy format, so GC log parsers and alerts keyed on the old lines stop working; use -Xlog:gc*:file=gc.log:time,uptime,level,tags

**Remediation.** Delete the flag from every launch file; `sb4scan facts` lists the -Xlog or collector replacement for each one. Start the exact command line on the target JDK before the rollout: the fatal ones abort with 'Unrecognized VM option', the others only warn and change behaviour silently.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/363

### F-00050 · JDK-003 · P1 · jdk · `pom.xml:56`

```java
<dependency>
```

**Message.** javax.xml.soap:javax.xml.soap-api:1.4.0 — Java EE SAAJ API: the JDK stopped shipping it in 11 (JEP 320) and it needs a runtime (com.sun.xml.messaging.saaj:saaj-impl) — use jakarta.xml.soap:jakarta.xml.soap-api

**Remediation.** Add the Jakarta artifact for the API you keep (jakarta.xml.bind-api, jakarta.xml.ws-api, jakarta.activation-api) or migrate to the jakarta.* namespace for Boot 3/4; replace sun.misc.BASE64Encoder/Decoder with java.util.Base64 and com.sun.image.codec with ImageIO.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.4 h · **Ref.** https://openjdk.org/jeps/320

### F-00051 · JDK-006 · P1 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:47`

```java
f.setAccessible(true);
```

**Message.** .setAccessible(true) on a JDK-internal member throws InaccessibleObjectException since JDK 17 (JEP 403: --illegal-access=permit is gone) — add --add-opens <module>/<package>=ALL-UNNAMED to every launch file; none of the Dockerfiles, scripts or manifests carries --add-opens

**Remediation.** Open the exact package in every launch file: --add-opens java.base/java.lang=ALL-UNNAMED (and --add-exports for internal classes), or replace the reflection with a supported API. Class.forName("sun.*") is not fixed by flags — move to the public API.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/403

### F-00052 · JDK-006 · P1 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:54`

```java
theUnsafe.setAccessible(true);
```

**Message.** .setAccessible(true) on a JDK-internal member throws InaccessibleObjectException since JDK 17 (JEP 403: --illegal-access=permit is gone) — add --add-opens <module>/<package>=ALL-UNNAMED to every launch file; none of the Dockerfiles, scripts or manifests carries --add-opens

**Remediation.** Open the exact package in every launch file: --add-opens java.base/java.lang=ALL-UNNAMED (and --add-exports for internal classes), or replace the reflection with a supported API. Class.forName("sun.*") is not fixed by flags — move to the public API.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/403

### F-00053 · JDK-006 · P1 · jdk · `src/main/java/com/example/billing/util/FieldAccessor.java:13`

```java
f.setAccessible(true);
```

**Message.** .setAccessible(true) on a JDK-internal member throws InaccessibleObjectException since JDK 17 (JEP 403: --illegal-access=permit is gone) — add --add-opens <module>/<package>=ALL-UNNAMED to every launch file; none of the Dockerfiles, scripts or manifests carries --add-opens

**Remediation.** Open the exact package in every launch file: --add-opens java.base/java.lang=ALL-UNNAMED (and --add-exports for internal classes), or replace the reflection with a supported API. Class.forName("sun.*") is not fixed by flags — move to the public API.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/403

### F-00054 · JDK-007 · P1 · jdk · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:18`

```java
private static final SimpleDateFormat INVOICE_DATE = new SimpleDateFormat("dd/MM/yyyy");
```

**Message.** new SimpleDateFormat with the implicit default locale: since JDK 9 the default locale data is CLDR (JEP 252), so AM/PM markers, weekday and month names for the default (zh_CN) locale differ from the JDK 8 JRE data — pass Locale.ROOT for machine formats or use DateTimeFormatter.ofPattern(pattern, Locale.ROOT)

**Remediation.** For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/252

### F-00055 · JDK-007 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:32`

```java
SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
```

**Message.** new SimpleDateFormat with the implicit default locale: since JDK 9 the default locale data is CLDR (JEP 252), so AM/PM markers, weekday and month names for the default (zh_CN) locale differ from the JDK 8 JRE data — pass Locale.ROOT for machine formats or use DateTimeFormatter.ofPattern(pattern, Locale.ROOT)

**Remediation.** For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/252

### F-00056 · JDK-007 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:34`

```java
String header = DateFormat.getDateTimeInstance().format(new java.util.Date());
```

**Message.** DateFormat.getDateTimeInstance() with no locale argument: the result follows the default locale data, which is CLDR since JDK 9 (JEP 252) — zh_CN date/time strings change between JDK 8 and 21/25; pass Locale.ROOT (or the target locale) and verify the output

**Remediation.** For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/252

### F-00057 · JDK-007 · P1 · jdk · `src/main/java/com/example/billing/web/InvoiceController.java:21`

```java
private final SimpleDateFormat timestamp = new SimpleDateFormat("yyyyMMddHHmmss", Locale.CHINA);
```

**Message.** new SimpleDateFormat with Locale.CHINA: CLDR (default since JDK 9, JEP 252) renders zh_CN differently from the JDK 8 JRE data (上午/下午 vs AM/PM, 星期一 vs 周一, week starting Monday) — pin the symbols with an explicit DateTimeFormatter

**Remediation.** For machine-readable output pass Locale.ROOT (SimpleDateFormat(pattern, Locale.ROOT), DateTimeFormatter.ofPattern(pattern, Locale.ROOT)); for zh_CN UI text pin the symbols explicitly (DateTimeFormatterBuilder.withLocale + DecimalFormatSymbols) and re-golden the expected strings, because JDK 8's JRE locale data and JDK 9+'s CLDR render AM/PM, weekday and month names differently.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/252

### F-00058 · JDK-008 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:25`

```java
String payload = new String(document);
```

**Message.** new String(document) decodes with the default charset: UTF-8 since JDK 18 (JEP 400) but the platform encoding before, so byte[] produced elsewhere (GBK, ISO-8859-1) turn into mojibake after the upgrade — use new String(bytes, StandardCharsets.UTF_8)

**Remediation.** Pass the charset the protocol or file format requires: new String(bytes, StandardCharsets.UTF_8), String.getBytes(StandardCharsets.UTF_8), new FileReader(file, charset), new FileWriter(file, charset), new InputStreamReader(in, charset). On JDK 8–17 the default followed LANG/LC_ALL (GBK, ANSI, ...), so files written before the upgrade decode differently afterwards.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/400

### F-00059 · JDK-008 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:37`

```java
FileReader reader = new FileReader(new File("/opt/billing/templates/invoice.txt"));
```

**Message.** new FileReader(file) decodes with the default charset (UTF-8 since JDK 18, JEP 400; platform encoding before) — use new FileReader(file, charset)

**Remediation.** Pass the charset the protocol or file format requires: new String(bytes, StandardCharsets.UTF_8), String.getBytes(StandardCharsets.UTF_8), new FileReader(file, charset), new FileWriter(file, charset), new InputStreamReader(in, charset). On JDK 8–17 the default followed LANG/LC_ALL (GBK, ANSI, ...), so files written before the upgrade decode differently afterwards.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/400

### F-00060 · JDK-008 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:60`

```java
return ("<invoice><number>" + invoice.getNumber() + "</number></invoice>").getBytes();
```

**Message.** getBytes() without a charset used the platform encoding on JDK 8–17 and UTF-8 since JDK 18 (JEP 400): on a GBK/ISO-8859-1 host the bytes change — pass StandardCharsets.UTF_8 or the charset the protocol requires

**Remediation.** Pass the charset the protocol or file format requires: new String(bytes, StandardCharsets.UTF_8), String.getBytes(StandardCharsets.UTF_8), new FileReader(file, charset), new FileWriter(file, charset), new InputStreamReader(in, charset). On JDK 8–17 the default followed LANG/LC_ALL (GBK, ANSI, ...), so files written before the upgrade decode differently afterwards.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/400

### F-00061 · JDK-008 · P1 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:23`

```java
FileWriter writer = new FileWriter(out.toFile());
```

**Message.** new FileWriter(...) encodes with the default charset (UTF-8 since JDK 18, JEP 400; platform encoding before) — use new FileWriter(file, charset) (the (file, append) overload still uses the default charset)

**Remediation.** Pass the charset the protocol or file format requires: new String(bytes, StandardCharsets.UTF_8), String.getBytes(StandardCharsets.UTF_8), new FileReader(file, charset), new FileWriter(file, charset), new InputStreamReader(in, charset). On JDK 8–17 the default followed LANG/LC_ALL (GBK, ANSI, ...), so files written before the upgrade decode differently afterwards.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/400

### F-00062 · JDK-008 · P1 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:30`

```java
InputStreamReader reader = new InputStreamReader(in);
```

**Message.** new InputStreamReader(in/out) uses the default charset (UTF-8 since JDK 18, JEP 400; platform encoding before) — pass the charset the peer expects, e.g. new InputStreamReader(in, StandardCharsets.UTF_8)

**Remediation.** Pass the charset the protocol or file format requires: new String(bytes, StandardCharsets.UTF_8), String.getBytes(StandardCharsets.UTF_8), new FileReader(file, charset), new FileWriter(file, charset), new InputStreamReader(in, charset). On JDK 8–17 the default followed LANG/LC_ALL (GBK, ANSI, ...), so files written before the upgrade decode differently afterwards.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/400

### F-00063 · JDK-008 · P1 · jdk · `src/main/java/com/example/billing/service/PdfExportService.java:40`

```java
Charset platform = Charset.defaultCharset();
```

**Message.** Charset.defaultCharset() is always UTF-8 since JDK 18 (JEP 400) regardless of LANG/LC_ALL, while JDK 8–17 returned the platform encoding — code that branches on it takes a different path after the upgrade; compare against the explicit charset instead

**Remediation.** Pass the charset the protocol or file format requires: new String(bytes, StandardCharsets.UTF_8), String.getBytes(StandardCharsets.UTF_8), new FileReader(file, charset), new FileWriter(file, charset), new InputStreamReader(in, charset). On JDK 8–17 the default followed LANG/LC_ALL (GBK, ANSI, ...), so files written before the upgrade decode differently afterwards.

**Automation.** manual · **Effort.** 0.2 h · **Ref.** https://openjdk.org/jeps/400

### F-00064 · JDK-010 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:54`

```java
protected void finalize() throws Throwable {
```

**Message.** finalize() override is deprecated for removal (JEP 421, JDK 18): it runs on the single finalizer thread with no ordering guarantee and is ignored by virtual-thread code — use AutoCloseable/try-with-resources or a java.lang.ref.Cleaner

**Remediation.** Use try-with-resources / AutoCloseable for scarce resources and java.lang.ref.Cleaner for native memory; delete the finalize() override. Finalizers run on a single thread with no ordering guarantee and JDK 18+ prints a warning on first use.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/421

### F-00065 · JDK-011 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:38`

```java
Integer retries = new Integer(3);
```

**Message.** new Integer(...) is terminally deprecated (JEP 390, JDK 16) and will be removed — use Integer.valueOf(...)

**Remediation.** Replace with the valueOf factory (Integer.valueOf(x) and friends): identical semantics, cached for small values, and the constructors are marked for removal.

**Automation.** `org.openrewrite.java.migrate.Java8toJava21` · **Effort.** 0.05 h · **Ref.** https://openjdk.org/jeps/390

### F-00066 · JDK-011 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:39`

```java
Long timeout = new Long(30L);
```

**Message.** new Long(...) is terminally deprecated (JEP 390, JDK 16) and will be removed — use Long.valueOf(...)

**Remediation.** Replace with the valueOf factory (Integer.valueOf(x) and friends): identical semantics, cached for small values, and the constructors are marked for removal.

**Automation.** `org.openrewrite.java.migrate.Java8toJava21` · **Effort.** 0.05 h · **Ref.** https://openjdk.org/jeps/390

### F-00067 · JDK-011 · P1 · jdk · `src/test/java/com/example/billing/service/InvoiceServiceTest.java:24`

```java
Integer retries = new Integer(3);
```

**Message.** new Integer(...) is terminally deprecated (JEP 390, JDK 16) and will be removed — use Integer.valueOf(...)

**Remediation.** Replace with the valueOf factory (Integer.valueOf(x) and friends): identical semantics, cached for small values, and the constructors are marked for removal.

**Automation.** `org.openrewrite.java.migrate.Java8toJava21` · **Effort.** 0.05 h · **Ref.** https://openjdk.org/jeps/390

### F-00068 · JDK-012 · P1 · jdk · `pom.xml:61`

```java
<dependency>
```

**Message.** javax.annotation:javax.annotation-api is only needed while javax.annotation imports remain: it is not managed by Boot 3/4 and it hides the lifecycle trap (javax @PostConstruct is never invoked) — replace with jakarta.annotation:jakarta.annotation-api

**Remediation.** Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) or Spring's own @Nullable.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.2 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00069 · JDK-012 · P1 · jdk · `pom.xml:66`

```java
<dependency>
```

**Message.** com.google.code.findbugs:jsr305 carries javax.annotation.Nullable/Nonnull with no Jakarta successor — migrate usages to org.jspecify:jspecify and drop the dependency

**Remediation.** Switch lifecycle and injection annotations to jakarta.annotation (Boot 3/4 manages jakarta.annotation-api): javax @PostConstruct/@PreDestroy are never invoked and javax @Resource fields stay null. Move JSR-305 nullness annotations to org.jspecify:jspecify (org.jspecify.annotations.Nullable) or Spring's own @Nullable.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.2 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-3.0-Migration-Guide

### F-00070 · JDK-013 · P1 · jdk · `Dockerfile:8`

```java
ENV JAVA_OPTS="-Xmx768m -XX:+UseConcMarkSweepGC -XX:MaxPermSize=256m"
```

**Message.** hardcoded -Xmx768m in a container launch file ignores the cgroup memory limit (OOM-kill when the limit is lower, unused memory when it is higher): no -XX:MaxRAMPercentage found in any Dockerfile, script or manifest — use -XX:MaxRAMPercentage=75.0

**Remediation.** Drop UseCGroupMemoryLimitForHeap (cgroup limits are honoured automatically since JDK 10). Replace a fixed -Xmx with -XX:MaxRAMPercentage=75.0 so the heap follows the container memory limit; keep -Xms unset unless the workload needs it.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00071 · JDK-013 · P1 · jdk · `Dockerfile.jdk21:8`

```java
ENV JAVA_OPTS="-XX:+UnlockExperimentalVMOptions -XX:+UseZGC -XX:-ZGenerational -Xmx1g"
```

**Message.** hardcoded -Xmx1g in a container launch file ignores the cgroup memory limit (OOM-kill when the limit is lower, unused memory when it is higher): no -XX:MaxRAMPercentage found in any Dockerfile, script or manifest — use -XX:MaxRAMPercentage=75.0

**Remediation.** Drop UseCGroupMemoryLimitForHeap (cgroup limits are honoured automatically since JDK 10). Replace a fixed -Xmx with -XX:MaxRAMPercentage=75.0 so the heap follows the container memory limit; keep -Xms unset unless the workload needs it.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00072 · JDK-013 · P1 · jdk · `Procfile:1`

```java
web: java -XX:+UseConcMarkSweepGC -XX:+UseParNewGC -XX:MaxPermSize=256m -Xmx512m -Djava.security.egd=file:/dev/./urandom -jar target/legacy…
```

**Message.** hardcoded -Xmx512m in a container launch file ignores the cgroup memory limit (OOM-kill when the limit is lower, unused memory when it is higher): no -XX:MaxRAMPercentage found in any Dockerfile, script or manifest — use -XX:MaxRAMPercentage=75.0

**Remediation.** Drop UseCGroupMemoryLimitForHeap (cgroup limits are honoured automatically since JDK 10). Replace a fixed -Xmx with -XX:MaxRAMPercentage=75.0 so the heap follows the container memory limit; keep -Xms unset unless the workload needs it.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00073 · JDK-013 · P1 · jdk · `deploy/k8s/deployment.yaml:32`

```java
value: "-XX:+PrintGCDetails -XX:+UseZGC -Xmx1g"
```

**Message.** hardcoded -Xmx1g in a container launch file ignores the cgroup memory limit (OOM-kill when the limit is lower, unused memory when it is higher): no -XX:MaxRAMPercentage found in any Dockerfile, script or manifest — use -XX:MaxRAMPercentage=75.0

**Remediation.** Drop UseCGroupMemoryLimitForHeap (cgroup limits are honoured automatically since JDK 10). Replace a fixed -Xmx with -XX:MaxRAMPercentage=75.0 so the heap follows the container memory limit; keep -Xms unset unless the workload needs it.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00074 · JDK-013 · P1 · jdk · `start.sh:12`

```java
JAVA_OPTS="$JAVA_OPTS -XX:+UnlockExperimentalVMOptions -XX:+UseCGroupMemoryLimitForHeap -Xms512m -Xmx512m"
```

**Message.** hardcoded -Xmx512m in a container launch file ignores the cgroup memory limit (OOM-kill when the limit is lower, unused memory when it is higher): no -XX:MaxRAMPercentage found in any Dockerfile, script or manifest — use -XX:MaxRAMPercentage=75.0

**Remediation.** Drop UseCGroupMemoryLimitForHeap (cgroup limits are honoured automatically since JDK 10). Replace a fixed -Xmx with -XX:MaxRAMPercentage=75.0 so the heap follows the container memory limit; keep -Xms unset unless the workload needs it.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/specs/man/java.html

### F-00075 · JDK-014 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:27`

```java
URL endpoint = new URL("http://docs.internal.example.com/upload");
```

**Message.** new URL(...) is deprecated since JDK 20: the String constructors throw the checked MalformedURLException and URL equality performs DNS lookups — use URI.create(spec).toURL()

**Remediation.** Use URI.create(spec).toURL() (IllegalArgumentException on a bad spec instead of a checked exception) or new URI(...).toURL() when the spec is user input; compare URLs via URI, not URL.equals.

**Automation.** manual · **Effort.** 0.1 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/URL.html

### F-00076 · JDK-015 · P1 · jdk · `src/main/java/com/example/billing/service/TemplateScriptService.java:3`

```java
import jdk.nashorn.api.scripting.JSObject;
```

**Message.** jdk.nashorn.api.scripting.JSObject — Nashorn left the JDK in 15 (JEP 372): the jdk.nashorn.* packages are gone and the class fails to load (NoClassDefFoundError) — run scripts on GraalJS (org.graalvm.js:js) or port them to Java

**Remediation.** Add GraalJS (org.graalvm.js:js, polyglot) and the org.graalvm.js:js-scriptengine adapter if the scripts stay, or port the logic to Java. On JDK 15+ getEngineByName returns null and the NPE surfaces at the first script call in production.

**Automation.** manual · **Effort.** 1.0 h · **Ref.** https://openjdk.org/jeps/372

### F-00077 · JDK-015 · P1 · jdk · `src/main/java/com/example/billing/service/TemplateScriptService.java:13`

```java
private final ScriptEngine engine = new ScriptEngineManager().getEngineByName("nashorn");
```

**Message.** ScriptEngineManager.getEngineByName( with "nashorn" returns null on JDK 15+ (JEP 372 removed Nashorn): the NullPointerException surfaces at the first eval in production — add GraalJS (org.graalvm.js:js + js-scriptengine) or port the script to Java

**Remediation.** Add GraalJS (org.graalvm.js:js, polyglot) and the org.graalvm.js:js-scriptengine adapter if the scripts stay, or port the logic to Java. On JDK 15+ getEngineByName returns null and the NPE surfaces at the first script call in production.

**Automation.** manual · **Effort.** 1.0 h · **Ref.** https://openjdk.org/jeps/372

### F-00078 · JDK-015 · P1 · jdk · `src/main/java/com/example/billing/service/TemplateScriptService.java:21`

```java
return new ScriptEngineManager().getEngineByName("javascript");
```

**Message.** ScriptEngineManager.getEngineByName( with "javascript" returns null on JDK 15+ (JEP 372 removed Nashorn): the NullPointerException surfaces at the first eval in production — add GraalJS (org.graalvm.js:js + js-scriptengine) or port the script to Java

**Remediation.** Add GraalJS (org.graalvm.js:js, polyglot) and the org.graalvm.js:js-scriptengine adapter if the scripts stay, or port the logic to Java. On JDK 15+ getEngineByName returns null and the NPE surfaces at the first script call in production.

**Automation.** manual · **Effort.** 1.0 h · **Ref.** https://openjdk.org/jeps/372

### F-00079 · JDK-016 · P1 · jdk · `src/main/java/com/example/billing/service/SapClient.java:5`

```java
import sun.nio.ch.DirectBuffer;
```

**Message.** sun.nio.ch.DirectBuffer — sun.nio.ch is not exported by java.base (JEP 261): the cast fails with IllegalAccessError on JDK 9+ unless every launch file passes --add-exports java.base/sun.nio.ch=ALL-UNNAMED — use java.lang.ref.Cleaner or upgrade the library that reaches into it

**Remediation.** Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/261

### F-00080 · JDK-016 · P1 · jdk · `src/main/java/com/example/billing/service/SapClient.java:7`

```java
import javax.xml.soap.MessageFactory;
```

**Message.** javax.xml.soap.MessageFactory — SAAJ left the JDK in 11 (JEP 320): the import fails to compile unless jakarta.xml.soap:jakarta.xml.soap-api is on the classpath; use the jakarta.xml.soap namespace

**Remediation.** Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/261

### F-00081 · JDK-016 · P1 · jdk · `src/main/java/com/example/billing/service/SapClient.java:8`

```java
import javax.xml.soap.SOAPBody;
```

**Message.** javax.xml.soap.SOAPBody — SAAJ left the JDK in 11 (JEP 320): the import fails to compile unless jakarta.xml.soap:jakarta.xml.soap-api is on the classpath; use the jakarta.xml.soap namespace

**Remediation.** Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/261

### F-00082 · JDK-016 · P1 · jdk · `src/main/java/com/example/billing/service/SapClient.java:9`

```java
import javax.xml.soap.SOAPConnection;
```

**Message.** javax.xml.soap.SOAPConnection — SAAJ left the JDK in 11 (JEP 320): the import fails to compile unless jakarta.xml.soap:jakarta.xml.soap-api is on the classpath; use the jakarta.xml.soap namespace

**Remediation.** Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/261

### F-00083 · JDK-016 · P1 · jdk · `src/main/java/com/example/billing/service/SapClient.java:10`

```java
import javax.xml.soap.SOAPConnectionFactory;
```

**Message.** javax.xml.soap.SOAPConnectionFactory — SAAJ left the JDK in 11 (JEP 320): the import fails to compile unless jakarta.xml.soap:jakarta.xml.soap-api is on the classpath; use the jakarta.xml.soap namespace

**Remediation.** Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/261

### F-00084 · JDK-016 · P1 · jdk · `src/main/java/com/example/billing/service/SapClient.java:11`

```java
import javax.xml.soap.SOAPMessage;
```

**Message.** javax.xml.soap.SOAPMessage — SAAJ left the JDK in 11 (JEP 320): the import fails to compile unless jakarta.xml.soap:jakarta.xml.soap-api is on the classpath; use the jakarta.xml.soap namespace

**Remediation.** Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/261

### F-00085 · JDK-016 · P1 · jdk · `src/main/java/com/example/billing/service/SapClient.java:36`

```java
((sun.nio.ch.DirectBuffer) buffer).cleaner().clean();
```

**Message.** sun.nio.ch.DirectBuffer — sun.nio.ch is not exported by java.base (JEP 261): the cast fails with IllegalAccessError on JDK 9+ unless every launch file passes --add-exports java.base/sun.nio.ch=ALL-UNNAMED — use java.lang.ref.Cleaner or upgrade the library that reaches into it

**Remediation.** Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/261

### F-00086 · JDK-016 · P1 · jdk · `src/main/java/com/example/billing/service/SapClient.java:40`

```java
return sun.reflect.Reflection.getCallerClass(2);
```

**Message.** sun.reflect.Reflection — getCallerClass(int) was removed in JDK 9 and the class is terminally deprecated; use StackWalker (JEP 259) or MethodHandles.Lookup.lookupClass()

**Remediation.** Move SAAJ code to jakarta.xml.soap:jakarta.xml.soap-api, replace Reflection.getCallerClass with StackWalker (JEP 259), drop DirectBuffer cleaner hacks in favour of java.lang.ref.Cleaner or library upgrades, and use jakarta.xml.bind with org.glassfish.jaxb:jaxb-runtime instead of com.sun.xml.internal. --add-exports java.base/sun.nio.ch=ALL-UNNAMED is a bridge, not a fix.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/261

### F-00087 · JDK-017 · P1 · jdk · `Dockerfile.jdk21:8`

```java
ENV JAVA_OPTS="-XX:+UnlockExperimentalVMOptions -XX:+UseZGC -XX:-ZGenerational -Xmx1g"
```

**Message.** -XX:-ZGenerational selects non-generational ZGC, which was removed in JDK 24 (JEP 490): JDK 24/25 ignore the flag with a warning and run generational ZGC, so the heap profile tuned on JDK 21 does not apply — delete the flag

**Remediation.** Pin the mode for the fleet: JDK 21 needs -XX:+UseZGC -XX:+ZGenerational (JEP 439), JDK 23+ defaults to generational (JEP 474) and JDK 24+ ignores the flag with a warning (JEP 490). Remove -XX:-ZGenerational and keep the flag set identical across environments.

**Automation.** manual · **Effort.** 0.1 h · **Ref.** https://openjdk.org/jeps/490

### F-00088 · JDK-017 · P1 · jdk · `deploy/k8s/deployment.yaml:32`

```java
value: "-XX:+PrintGCDetails -XX:+UseZGC -Xmx1g"
```

**Message.** -XX:+UseZGC without -XX:+ZGenerational: JDK 21 runs non-generational ZGC (JEP 439) while JDK 23+ runs generational (JEP 474, the only mode since JDK 24), so the same script yields different heap behaviour per JDK — add -XX:+ZGenerational for JDK 21 and drop it once the fleet is on 24+

**Remediation.** Pin the mode for the fleet: JDK 21 needs -XX:+UseZGC -XX:+ZGenerational (JEP 439), JDK 23+ defaults to generational (JEP 474) and JDK 24+ ignores the flag with a warning (JEP 490). Remove -XX:-ZGenerational and keep the flag set identical across environments.

**Automation.** manual · **Effort.** 0.1 h · **Ref.** https://openjdk.org/jeps/490

### F-00089 · JDK-019 · P1 · jdk · `Dockerfile:2`

```java
FROM openjdk:8u212-jre-alpine
```

**Message.** base image openjdk:8u212-jre-alpine is pinned to JDK 8: the JDK 21/25 upgrade needs a JDK 21+ base image — switch to eclipse-temurin:21-jre (or 25-jre, or your vendor's equivalent) in the same change as the compiler release

**Remediation.** Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.

**Automation.** `org.openrewrite.java.migrate.UpgradeToJava21` · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/247

### F-00090 · JDK-019 · P1 · jdk · `pom.xml:23`

```java
<java.version>1.8</java.version>
```

**Message.** <java.version>1.8</…> pins the build to Java 8: Boot 3 needs 17 and the JDK 21/25 target needs 21 — raise it to 21 (maven.compiler.release) before touching the base image

**Remediation.** Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.

**Automation.** `org.openrewrite.java.migrate.UpgradeToJava21` · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/247

### F-00091 · JDK-019 · P1 · jdk · `pom.xml:116`

```java
<plugin>
```

**Message.** maven-compiler-plugin 3.8.1 is older than 3.11.0: the first release validated on JDK 19+; older releases rely on plexus-compiler versions that break on JDK 21/25 and mishandle --release and <parameters> — pin 3.13.0 or newer

**Remediation.** Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.

**Automation.** `org.openrewrite.java.migrate.UpgradeToJava21` · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/247

### F-00092 · JDK-019 · P1 · jdk · `pom.xml:121`

```java
<source>1.8</source>
```

**Message.** <source>1.8</…> on a JDK 21/25 build: javac still links against the JDK 21 API (no --release guard, JEP 247), so code using newer APIs compiles and fails on older JDKs, and the plugin warns 'source value 8 is obsolete' — replace with <maven.compiler.release>21</maven.compiler.release>

**Remediation.** Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.

**Automation.** `org.openrewrite.java.migrate.UpgradeToJava21` · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/247

### F-00093 · JDK-019 · P1 · jdk · `pom.xml:122`

```java
<target>1.8</target>
```

**Message.** <target>1.8</…> on a JDK 21/25 build: javac still links against the JDK 21 API (no --release guard, JEP 247), so code using newer APIs compiles and fails on older JDKs, and the plugin warns 'source value 8 is obsolete' — replace with <maven.compiler.release>21</maven.compiler.release>

**Remediation.** Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.

**Automation.** `org.openrewrite.java.migrate.UpgradeToJava21` · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/247

### F-00094 · JDK-019 · P1 · jdk · `pom.xml:125`

```java
<plugin>
```

**Message.** maven-surefire-plugin 2.22.2 is older than 3.0.0: the 2.x forked booter fails on JDK 17+ ('The forked VM terminated without properly saying goodbye', module-path and reflective-access errors) — pin 3.2.5 or newer

**Remediation.** Set <maven.compiler.release>21</maven.compiler.release> (or java.version 21) instead of source/target so javac guards API usage with --release (JEP 247); in Gradle use a 21 toolchain or options.release.set(21) instead of sourceCompatibility; pin maven-compiler-plugin 3.13+ and maven-surefire-plugin 3.2+ (Boot 3/4 manage them); run Gradle 8.5+ on JDK 21; move every Dockerfile base image to a JDK 21+ tag.

**Automation.** `org.openrewrite.java.migrate.UpgradeToJava21` · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/247

### F-00095 · JDK-020 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:44`

```java
Process process = Runtime.getRuntime().exec("tar czf /backup/billing-" + System.currentTimeMillis() + ".tgz /data/billing");
```

**Message.** Runtime.getRuntime().exec(+ System.currentTimeMillis() +) uses a String overload deprecated since JDK 18: it splits the command with a tokenizer (quoted arguments break) and throws a checked IOException — use new ProcessBuilder(command, args...).start()

**Remediation.** Return SpringApplication.exit(ctx) from main (or throw from a runner) instead of System.exit so graceful shutdown, @PreDestroy and pool drain run; use ProcessBuilder(...).start() for commands; delete runFinalizersOnExit (compile error since JDK 11) and runFinalization (JEP 421).

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/421

### F-00096 · JDK-020 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:50`

```java
System.exit(2);
```

**Message.** System.exit(in service code) kills the JVM immediately: Spring Boot graceful shutdown (server.shutdown=graceful), @PreDestroy callbacks and the HikariCP drain never run — return SpringApplication.exit(ctx) from main or throw from the runner

**Remediation.** Return SpringApplication.exit(ctx) from main (or throw from a runner) instead of System.exit so graceful shutdown, @PreDestroy and pool drain run; use ProcessBuilder(...).start() for commands; delete runFinalizersOnExit (compile error since JDK 11) and runFinalization (JEP 421).

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/421

### F-00097 · JDK-020 · P1 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:55`

```java
System.runFinalization();
```

**Message.** runFinalization() is deprecated for removal (JEP 421, JDK 18): it forces finalization with no guarantee and prints a warning — delete the call

**Remediation.** Return SpringApplication.exit(ctx) from main (or throw from a runner) instead of System.exit so graceful shutdown, @PreDestroy and pool drain run; use ProcessBuilder(...).start() for commands; delete runFinalizersOnExit (compile error since JDK 11) and runFinalization (JEP 421).

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://openjdk.org/jeps/421

### F-00098 · SB4-001 · P1 · starters · `pom.xml:27`

```java
<dependency>
```

**Message.** spring-boot-starter-web is deprecated in Boot 4; the MVC starter is now spring-boot-starter-webmvc

**Remediation.** Replace the artifactId with spring-boot-starter-webmvc (keep exclusions as they are).

**Automation.** `io.quietstack.sb4recipes.sb4-starters` · **Effort.** 0.1 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00099 · SB4-024 · P1 · jakarta · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:7`

```java
import javax.annotation.PostConstruct;
```

**Message.** Java EE import javax.annotation.PostConstruct — switch to jakarta.annotation.PostConstruct (Jakarta EE 11 baseline)

**Remediation.** Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.1 h · **Ref.** https://jakarta.ee/specifications/11/

### F-00100 · SB4-024 · P1 · jakarta · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:8`

```java
import javax.annotation.PreDestroy;
```

**Message.** Java EE import javax.annotation.PreDestroy — switch to jakarta.annotation.PreDestroy (Jakarta EE 11 baseline)

**Remediation.** Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.1 h · **Ref.** https://jakarta.ee/specifications/11/

### F-00101 · SB4-024 · P1 · jakarta · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:9`

```java
import javax.annotation.Resource;
```

**Message.** Java EE import javax.annotation.Resource — switch to jakarta.annotation.Resource (Jakarta EE 11 baseline)

**Remediation.** Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.1 h · **Ref.** https://jakarta.ee/specifications/11/

### F-00102 · SB4-024 · P1 · jakarta · `src/main/java/com/example/billing/model/Invoice.java:3`

```java
import javax.xml.bind.JAXBContext;
```

**Message.** Java EE import javax.xml.bind.JAXBContext — switch to jakarta.xml.bind.JAXBContext (Jakarta EE 11 baseline)

**Remediation.** Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.1 h · **Ref.** https://jakarta.ee/specifications/11/

### F-00103 · SB4-024 · P1 · jakarta · `src/main/java/com/example/billing/model/Invoice.java:4`

```java
import javax.xml.bind.JAXBException;
```

**Message.** Java EE import javax.xml.bind.JAXBException — switch to jakarta.xml.bind.JAXBException (Jakarta EE 11 baseline)

**Remediation.** Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.1 h · **Ref.** https://jakarta.ee/specifications/11/

### F-00104 · SB4-024 · P1 · jakarta · `src/main/java/com/example/billing/model/Invoice.java:5`

```java
import javax.xml.bind.annotation.XmlElement;
```

**Message.** Java EE import javax.xml.bind.annotation.XmlElement — switch to jakarta.xml.bind.annotation.XmlElement (Jakarta EE 11 baseline)

**Remediation.** Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.1 h · **Ref.** https://jakarta.ee/specifications/11/

### F-00105 · SB4-024 · P1 · jakarta · `src/main/java/com/example/billing/model/Invoice.java:6`

```java
import javax.xml.bind.annotation.XmlRootElement;
```

**Message.** Java EE import javax.xml.bind.annotation.XmlRootElement — switch to jakarta.xml.bind.annotation.XmlRootElement (Jakarta EE 11 baseline)

**Remediation.** Move to the jakarta.* equivalent (jakarta.servlet, jakarta.validation, jakarta.persistence, jakarta.annotation); if the file compiles today it is dead code — delete it.

**Automation.** `org.openrewrite.java.migrate.jakarta.JakartaEE10` · **Effort.** 0.1 h · **Ref.** https://jakarta.ee/specifications/11/

### F-00106 · SB4-027 · P1 · properties · `src/main/resources/application.yml:3`

```java
max-http-header-size: 16KB
```

**Message.** Property server.max-http-header-size moved to server.max-http-request-header-size in Boot 4 (silently ignored at the old key)

**Remediation.** Rename the key to the Boot 4 replacement (or delete it when removed); add spring-boot-properties-migrator temporarily on Boot 3.5 to surface every stale key at startup.

**Automation.** `io.quietstack.sb4recipes.sb4-properties` · **Effort.** 0.05 h · **Ref.** https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide

### F-00107 · JDK-018 · P2 · jdk · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:18`

```java
private static final SimpleDateFormat INVOICE_DATE = new SimpleDateFormat("dd/MM/yyyy");
```

**Message.** static SimpleDateFormat is shared by every thread; the class is not synchronized, so concurrent format() calls corrupt the output — DateTimeFormatter is immutable, or keep a ThreadLocal<SimpleDateFormat>

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00108 · JDK-018 · P2 · jdk · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:30`

```java
System.out.println("billing started at " + INVOICE_DATE.format(new Date()));
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00109 · JDK-018 · P2 · jdk · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:35`

```java
System.out.println("billing stopped at " + INVOICE_DATE.format(new Date()));
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00110 · JDK-018 · P2 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:33`

```java
String stamp = fmt.format(new java.util.Date());
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00111 · JDK-018 · P2 · jdk · `src/main/java/com/example/billing/service/InvoiceService.java:34`

```java
String header = DateFormat.getDateTimeInstance().format(new java.util.Date());
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00112 · JDK-018 · P2 · jdk · `src/main/java/com/example/billing/web/InvoiceController.java:21`

```java
private final SimpleDateFormat timestamp = new SimpleDateFormat("yyyyMMddHHmmss", Locale.CHINA);
```

**Message.** SimpleDateFormat held in a singleton bean field: Spring creates one instance, so concurrent requests format through the same non-thread-safe object — use DateTimeFormatter or a ThreadLocal

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00113 · JDK-018 · P2 · jdk · `src/main/java/com/example/billing/web/InvoiceController.java:31`

```java
invoice.setIssuedOn(new Date());
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00114 · JDK-018 · P2 · jdk · `src/main/java/com/example/billing/web/InvoiceController.java:32`

```java
return JSON.toJSONString(invoice, SerializerFeature.WriteMapNullValue) + timestamp.format(new Date()) + invoiceService.render(id);
```

**Message.** java.util.Date is mutable and bound to the default time zone: its accessors and toString() depend on the platform zone, and JDK 9+ ships newer tzdb/CLDR data than JDK 8 — use Instant (machine timestamps) or LocalDateTime/ZonedDateTime (java.time)

**Remediation.** Use java.time (Instant for machine timestamps, ZonedDateTime/LocalDateTime for wall-clock values) and DateTimeFormatter (immutable, thread-safe); keep SimpleDateFormat out of static or singleton-bean fields, or guard it with ThreadLocal. Re-check time-zone expectations: JDK 9+ ships newer tzdb data.

**Automation.** manual · **Effort.** 0.3 h · **Ref.** https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/text/SimpleDateFormat.html

### F-00115 · SB4-026 · P2 · persistence · `src/main/resources/application.yml:19`

```java
use-new-id-generator-mappings: false
```

**Message.** Property spring.jpa.hibernate.use-new-id-generator-mappings=false has no effect with Hibernate 7; remove it

**Remediation.** Delete the property: Hibernate 7 detects the dialect itself and the generator-mapping/JTA keys are ignored.

**Automation.** `io.quietstack.sb4recipes.sb4-hibernate-7` · **Effort.** 0.1 h · **Ref.** https://hibernate.org/orm/documentation/

### F-00116 · SB4-026 · P2 · persistence · `src/main/resources/application.yml:22`

```java
dialect: org.hibernate.dialect.MySQL5InnoDBDialect
```

**Message.** Property spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQL5InnoDBDialect has no effect with Hibernate 7; remove it

**Remediation.** Delete the property: Hibernate 7 detects the dialect itself and the generator-mapping/JTA keys are ignored.

**Automation.** `io.quietstack.sb4recipes.sb4-hibernate-7` · **Effort.** 0.1 h · **Ref.** https://hibernate.org/orm/documentation/

### F-00117 · SB4-030 · P2 · virtual-threads · `src/main/java/com/example/billing/config/BillingAutoConfiguration.java:18`

```java
private static final SimpleDateFormat INVOICE_DATE = new SimpleDateFormat("dd/MM/yyyy");
```

**Message.** Shared static SimpleDateFormat/DecimalFormat is not thread-safe; with virtual threads the per-thread-instance fix becomes a memory cost — use DateTimeFormatter (immutable)

**Remediation.** Remove ThreadLocal state in finally blocks (or use ScopedValue on Java 25, JEP 506), propagate MDC with a TaskDecorator/ContextSnapshot, replace static SimpleDateFormats with DateTimeFormatter, and avoid MODE_INHERITABLETHREADLOCAL with pooled executors.

**Automation.** manual · **Effort.** 0.5 h · **Ref.** https://openjdk.org/jeps/506

### F-00118 · SB4-037 · P2 · persistence · `src/main/resources/application.yml:1`

```java
server:
```

**Message.** No explicit spring.jpa.open-in-view=false: Spring Boot defaults to true and keeps the EntityManager and JDBC connection open through view rendering/serialization — set spring.jpa.open-in-view=false in application.yml or application.properties

**Remediation.** Set spring.jpa.open-in-view=false in application.yml/application.properties (open-in-view is a warning-level performance and connection-lifetime risk, not a compile error) and fetch lazy associations inside the service transaction with fetch joins or DTO projections.

**Automation.** manual · **Effort.** 0.1 h · **Ref.** https://docs.spring.io/spring-boot/how-to/data-access.html#howto.data-access.open-in-view

