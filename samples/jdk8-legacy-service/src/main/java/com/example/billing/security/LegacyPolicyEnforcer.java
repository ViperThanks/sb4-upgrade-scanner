package com.example.billing.security;

import java.security.AccessController;
import java.security.PrivilegedAction;

/** Leftover from the JDK 8 sandbox era: checks a SecurityManager and stops runaway workers. */
public class LegacyPolicyEnforcer {

    public boolean restricted() {
        SecurityManager security = System.getSecurityManager();
        return security != null;
    }

    public String homeDirectory() {
        return AccessController.doPrivileged((PrivilegedAction<String>) () -> System.getProperty("user.home"));
    }

    public void stop(Thread worker) {
        worker.stop();
    }

    public void pause(Thread worker) {
        worker.suspend();
    }

    public void resume(Thread worker) {
        worker.resume();
    }
}
