package com.example.billing.service;

import org.springframework.stereotype.Service;
import sun.misc.Unsafe;

import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class PdfExportService {

    private static final Unsafe UNSAFE = unsafe();

    public Path writeText(long invoiceId, String body) throws IOException {
        Path out = Paths.get("/tmp", "invoice-" + invoiceId + ".txt");
        FileWriter writer = new FileWriter(out.toFile());
        writer.write(body);
        writer.close();
        return out;
    }

    public String readTemplate(InputStream in) throws IOException {
        InputStreamReader reader = new InputStreamReader(in);
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = reader.read()) != -1) {
            sb.append((char) c);
        }
        return sb.toString();
    }

    public String detectEncoding(Path file) throws IOException {
        Charset platform = Charset.defaultCharset();
        byte[] head = Files.readAllBytes(file);
        return platform.name() + "-" + head.length;
    }

    public long offsetOf(String field) throws Exception {
        Field f = String.class.getDeclaredField(field);
        f.setAccessible(true);
        return UNSAFE.objectFieldOffset(f);
    }

    private static Unsafe unsafe() {
        try {
            Field theUnsafe = Unsafe.class.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            return (Unsafe) theUnsafe.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
