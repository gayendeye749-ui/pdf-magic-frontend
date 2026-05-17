package com.pdfservice.corba;

import PdfCorba.PDFService;

public class PdfCorbaClient {
    public static PDFService getService() {
        PDFService service = PdfCorbaServer.getService();
        if (service == null) {
            throw new IllegalStateException("CORBA PDFService is not initialized yet");
        }
        return service;
    }
}
