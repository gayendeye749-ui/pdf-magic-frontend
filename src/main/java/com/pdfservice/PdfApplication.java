package com.pdfservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.pdfservice.corba.PdfCorbaServer;

@SpringBootApplication
public class PdfApplication {
    public static void main(String[] args) {
        PdfCorbaServer.startServer();
        if (PdfCorbaServer.waitForService(10000) == null) {
            System.err.println("[CORBA] Impossible de démarrer le service CORBA dans le délai imparti.");
        }
        SpringApplication.run(PdfApplication.class, args);
    }
}
