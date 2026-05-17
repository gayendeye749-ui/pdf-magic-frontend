package com.pdfservice.corba;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.multipdf.Splitter;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageTree;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;

import PdfCorba.PDFServicePOA;
import PdfCorba.PdfInfo;

public class PdfCorbaServiceImpl extends PDFServicePOA {

    @Override
    public byte[] merge(byte[][] files) {
        try {
            PDFMergerUtility merger = new PDFMergerUtility();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            for (byte[] file : files) {
                merger.addSource(new ByteArrayInputStream(file));
            }
            merger.setDestinationStream(out);
            merger.mergeDocuments(null);
            return out.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public byte[] split(byte[] file, int start, int end) {
        try (PDDocument doc = PDDocument.load(new ByteArrayInputStream(file))) {
            Splitter splitter = new Splitter();
            splitter.setStartPage(start);
            splitter.setEndPage(end);
            splitter.setSplitAtPage(end - start + 1);
            java.util.List<PDDocument> docs = splitter.split(doc);
            try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                docs.get(0).save(out);
                return out.toByteArray();
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public String extractText(byte[] file) {
        try (PDDocument doc = PDDocument.load(new ByteArrayInputStream(file))) {
            return new PDFTextStripper().getText(doc);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public byte[] toImage(byte[] file, int dpi) {
        try (PDDocument doc = PDDocument.load(new ByteArrayInputStream(file))) {
            PDFRenderer renderer = new PDFRenderer(doc);
            BufferedImage img = renderer.renderImageWithDPI(0, dpi);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(img, "jpg", out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public byte[] createPdf(String content) {
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream contentStream = new PDPageContentStream(doc, page)) {
                contentStream.beginText();
                contentStream.setFont(PDType1Font.HELVETICA_BOLD, 12);
                contentStream.newLineAtOffset(100, 700);
                contentStream.showText(content);
                contentStream.endText();
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public byte[] protect(byte[] file, String password) {
        try (PDDocument doc = PDDocument.load(new ByteArrayInputStream(file))) {
            StandardProtectionPolicy spp = new StandardProtectionPolicy(password, password, new AccessPermission());
            doc.protect(spp);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public byte[] removePage(byte[] file, int pageIndex) {
        try (PDDocument doc = PDDocument.load(new ByteArrayInputStream(file))) {
            if (pageIndex >= 0 && pageIndex < doc.getNumberOfPages()) {
                doc.removePage(pageIndex);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            doc.save(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public PdfInfo info(byte[] file) {
        try (PDDocument doc = PDDocument.load(new ByteArrayInputStream(file))) {
            PdfInfo info = new PdfInfo();
            info.filename = "";
            long size = file.length;
            info.size_kb = (int) Math.max(1, size / 1024);
            info.size_mb = (int) Math.max(1, size / (1024 * 1024));
            info.pages = doc.getNumberOfPages();
            info.encrypted = doc.isEncrypted();
            info.title = doc.getDocumentInformation().getTitle();
            info.author = doc.getDocumentInformation().getAuthor();
            info.creator = doc.getDocumentInformation().getCreator();
            info.producer = doc.getDocumentInformation().getProducer();
            info.page_dims = "";
            PDPageTree pages = doc.getPages();
            if (pages.getCount() > 0) {
                PDRectangle mediaBox = pages.get(0).getMediaBox();
                float widthMm = mediaBox.getWidth() * 25.4f / 72f;
                float heightMm = mediaBox.getHeight() * 25.4f / 72f;
                info.page_dims = String.format("%.0f×%.0f", widthMm, heightMm);
            }
            return info;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
