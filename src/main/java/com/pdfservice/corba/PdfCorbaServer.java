package com.pdfservice.corba;

import org.omg.CORBA.ORB;
import org.omg.PortableServer.POA;
import org.omg.PortableServer.POAHelper;

import PdfCorba.PDFService;
import PdfCorba.PDFServiceHelper;

public class PdfCorbaServer {
    private static volatile PDFService serviceRef;
    private static final Object lock = new Object();

    public static void startServer() {
        Thread serverThread = new Thread(() -> {
            try {
                ORB orb = ORB.init(new String[] {}, null);
                POA rootpoa = POAHelper.narrow(orb.resolve_initial_references("RootPOA"));
                rootpoa.the_POAManager().activate();

                PdfCorbaServiceImpl servant = new PdfCorbaServiceImpl();
                org.omg.CORBA.Object ref = rootpoa.servant_to_reference(servant);
                serviceRef = PDFServiceHelper.narrow(ref);

                synchronized (lock) {
                    lock.notifyAll();
                }

                System.out.println("[CORBA] PDFService CORBA server ready.");
                orb.run();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, "CORBA-Server");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    public static PDFService getService() {
        return serviceRef;
    }

    public static PDFService waitForService(long timeoutMs) {
        long deadline = System.currentTimeMillis() + timeoutMs;
        synchronized (lock) {
            while (serviceRef == null && System.currentTimeMillis() < deadline) {
                try {
                    lock.wait(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        return serviceRef;
    }
}
