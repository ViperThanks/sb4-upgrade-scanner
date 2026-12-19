package com.example.billing.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import sun.nio.ch.DirectBuffer;

import javax.xml.soap.MessageFactory;
import javax.xml.soap.SOAPBody;
import javax.xml.soap.SOAPConnection;
import javax.xml.soap.SOAPConnectionFactory;
import javax.xml.soap.SOAPMessage;
import java.nio.ByteBuffer;

@Service
public class SapClient {

    @Value("${billing.sap.endpoint}")
    private String endpoint;

    public SOAPMessage buildEnvelope(String invoiceNumber) throws Exception {
        MessageFactory factory = MessageFactory.newInstance();
        SOAPMessage message = factory.createMessage();
        SOAPBody body = message.getSOAPBody();
        body.addBodyElement(body.getName("Invoice")).addTextNode(invoiceNumber);
        return message;
    }

    public void send(SOAPMessage message) throws Exception {
        SOAPConnection connection = SOAPConnectionFactory.newInstance().createConnection();
        connection.call(message, endpoint);
        connection.close();
    }

    /** Frees the off-heap staging buffer early, the JDK 8 way. */
    public void release(ByteBuffer buffer) {
        ((sun.nio.ch.DirectBuffer) buffer).cleaner().clean();
    }

    public Class<?> caller() {
        return sun.reflect.Reflection.getCallerClass(2);
    }
}
