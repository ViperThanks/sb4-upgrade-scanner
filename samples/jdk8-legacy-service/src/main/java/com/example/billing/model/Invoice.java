package com.example.billing.model;

import javax.xml.bind.JAXBContext;
import javax.xml.bind.JAXBException;
import javax.xml.bind.annotation.XmlElement;
import javax.xml.bind.annotation.XmlRootElement;
import java.math.BigDecimal;

@XmlRootElement
public class Invoice {

    private String number;
    private BigDecimal amount;
    private java.util.Date issuedOn;

    @XmlElement
    public String getNumber() {
        return number;
    }

    public void setNumber(String number) {
        this.number = number;
    }

    @XmlElement
    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    @XmlElement
    public java.util.Date getIssuedOn() {
        return issuedOn;
    }

    public void setIssuedOn(java.util.Date issuedOn) {
        this.issuedOn = issuedOn;
    }

    public JAXBContext context() throws JAXBException {
        return JAXBContext.newInstance(Invoice.class);
    }
}
