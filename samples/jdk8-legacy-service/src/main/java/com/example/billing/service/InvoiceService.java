package com.example.billing.service;

import com.example.billing.model.Invoice;
import org.springframework.stereotype.Service;
import sun.misc.BASE64Encoder;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.net.URL;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;

@Service
public class InvoiceService {

    private final BASE64Encoder encoder = new BASE64Encoder();

    /** Uploads the invoice document to the legacy document hub. */
    public String export(Invoice invoice) throws IOException {
        byte[] document = toXml(invoice);
        String payload = new String(document);
        String fingerprint = encoder.encode(document);
        URL endpoint = new URL("http://docs.internal.example.com/upload");
        return payload.length() + fingerprint + endpoint.getPath();
    }

    public String render(long id) throws SQLException, IOException {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        String stamp = fmt.format(new java.util.Date());
        String header = DateFormat.getDateTimeInstance().format(new java.util.Date());
        Connection connection = DriverManager.getConnection("jdbc:mysql://mysql.internal.example.com:3306/billing",
                "billing_app", System.getenv("BILLING_DB_PASSWORD"));
        FileReader reader = new FileReader(new File("/opt/billing/templates/invoice.txt"));
        Integer retries = new Integer(3);
        Long timeout = new Long(30L);
        return stamp + header + reader.read() + retries + timeout + connection.getAutoCommit();
    }

    public int backup() throws Exception {
        Process process = Runtime.getRuntime().exec("tar czf /backup/billing-" + System.currentTimeMillis() + ".tgz /data/billing");
        return process.waitFor();
    }

    public void failFast(String message) {
        System.err.println(message);
        System.exit(2);
    }

    @Override
    protected void finalize() throws Throwable {
        System.runFinalization();
        super.finalize();
    }

    private static byte[] toXml(Invoice invoice) {
        return ("<invoice><number>" + invoice.getNumber() + "</number></invoice>").getBytes();
    }
}
