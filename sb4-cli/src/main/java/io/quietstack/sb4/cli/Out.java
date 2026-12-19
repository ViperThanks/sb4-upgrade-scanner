package io.quietstack.sb4.cli;

import java.io.PrintWriter;

/** Access to picocli's output streams so tests can capture them without System.out tricks. */
public interface Out {
    PrintWriter out();

    PrintWriter err();
}
