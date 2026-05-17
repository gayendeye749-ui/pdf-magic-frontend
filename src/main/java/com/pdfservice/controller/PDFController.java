package com.pdfservice.controller;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageTree;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.JPEGFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.pdfservice.corba.PdfCorbaClient;

@RestController
@RequestMapping("/api/pdf")
@CrossOrigin("*") // Autorise les appels du navigateur
public class PDFController {

    @PostMapping("/merge")
    public ResponseEntity<byte[]> merge(@RequestParam("files") MultipartFile[] files) throws IOException {
        byte[][] payload = new byte[files.length][];
        for (int i = 0; i < files.length; i++) {
            payload[i] = files[i].getBytes();
        }
        byte[] merged = PdfCorbaClient.getService().merge(payload);
        return downloadFile(merged, "fusion.pdf", MediaType.APPLICATION_PDF);
    }
    @PostMapping("/remove-pages")
    public ResponseEntity<byte[]> removePages(@RequestParam("file") MultipartFile file, @RequestParam int pageIndex) throws IOException {
        byte[] result = PdfCorbaClient.getService().removePage(file.getBytes(), pageIndex);
        return downloadFile(result, "page_supprimee.pdf", MediaType.APPLICATION_PDF);
    }

    @PostMapping("/create")
    public ResponseEntity<byte[]> createPdf(@RequestParam String content) {
        byte[] pdf = PdfCorbaClient.getService().createPdf(content);
        return downloadFile(pdf, "nouveau.pdf", MediaType.APPLICATION_PDF);
    }
    @PostMapping("/split")
    public ResponseEntity<byte[]> split(@RequestParam("file") MultipartFile file, @RequestParam int start, @RequestParam int end) throws IOException {
        byte[] result = PdfCorbaClient.getService().split(file.getBytes(), start, end);
        return downloadFile(result, "extrait.pdf", MediaType.APPLICATION_PDF);
    }

    @PostMapping("/extract-text")
    public String extractText(@RequestParam("file") MultipartFile file) throws IOException {
        return PdfCorbaClient.getService().extractText(file.getBytes());
    }

    @PostMapping("/to-image")
    public ResponseEntity<byte[]> toImage(@RequestParam("file") MultipartFile file) throws IOException {
        byte[] image = PdfCorbaClient.getService().toImage(file.getBytes(), 150);
        return downloadFile(image, "preview.jpg", MediaType.IMAGE_JPEG);
    }

    @PostMapping("/protect")
    public ResponseEntity<byte[]> protect(@RequestParam("file") MultipartFile file, @RequestParam String password) throws IOException {
        byte[] protectedFile = PdfCorbaClient.getService().protect(file.getBytes(), password);
        return downloadFile(protectedFile, "protege.pdf", MediaType.APPLICATION_PDF);
    }

    @PostMapping("/compress")
    public ResponseEntity<byte[]> compress(@RequestParam("file") MultipartFile file) throws IOException {
        byte[] input = file.getBytes();
        byte[] output = compressPdf(input, 1.0f, 0.6f);
        String ratioHeader = "0%";
        if (input.length > 0) {
            ratioHeader = String.format("%.1f%%", (1.0 - ((double) output.length / input.length)) * 100.0);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=compressed.pdf")
                .header("X-Compression-Ratio", ratioHeader)
                .contentType(MediaType.APPLICATION_PDF)
                .body(output);
    }

    @PostMapping("/watermark")
    public ResponseEntity<byte[]> watermark(@RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "CONFIDENTIEL") String text,
            @RequestParam(defaultValue = "0.15") float opacity,
            @RequestParam(defaultValue = "888888") String color) throws IOException {
        byte[] output = renderPdfWithWatermark(file.getBytes(), text, opacity, color);
        return downloadFile(output, "watermarked.pdf", MediaType.APPLICATION_PDF);
    }

    @PostMapping("/rotate")
    public ResponseEntity<byte[]> rotate(@RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "90") int angle,
            @RequestParam(defaultValue = "all") String pages) throws IOException {
        byte[] output = rotatePdf(file.getBytes(), angle, pages);
        return downloadFile(output, "rotated.pdf", MediaType.APPLICATION_PDF);
    }

    @PostMapping("/info")
    public Map<String, Object> info(@RequestParam("file") MultipartFile file) throws IOException {
        return extractInfo(file.getBytes(), file.getOriginalFilename());
    }

    @PostMapping("/grayscale")
    public ResponseEntity<byte[]> grayscale(@RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "150") int dpi) throws IOException {
        byte[] output = convertToGrayscale(file.getBytes(), dpi);
        return downloadFile(output, "grayscale.pdf", MediaType.APPLICATION_PDF);
    }

    private byte[] compressPdf(byte[] input, float scale, float quality) throws IOException {
        try (PDDocument source = PDDocument.load(input); PDDocument target = new PDDocument()) {
            PDFRenderer renderer = new PDFRenderer(source);
            for (int i = 0; i < source.getNumberOfPages(); i++) {
                PDPage page = source.getPage(i);
                PDRectangle box = page.getMediaBox();
                BufferedImage image = renderer.renderImageWithDPI(i, 72 * scale);
                PDImageXObject img = JPEGFactory.createFromImage(target, image, quality);
                PDPage newPage = new PDPage(box);
                target.addPage(newPage);
                try (PDPageContentStream stream = new PDPageContentStream(target, newPage)) {
                    stream.drawImage(img, 0, 0, box.getWidth(), box.getHeight());
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            target.save(out);
            return out.toByteArray();
        }
    }

    private byte[] renderPdfWithWatermark(byte[] input, String text, float opacity, String color) throws IOException {
        try (PDDocument source = PDDocument.load(input); PDDocument target = new PDDocument()) {
            PDFRenderer renderer = new PDFRenderer(source);
            Color overlay = parseColor(color);
            for (int i = 0; i < source.getNumberOfPages(); i++) {
                PDPage page = source.getPage(i);
                PDRectangle box = page.getMediaBox();
                BufferedImage image = renderer.renderImageWithDPI(i, 150);
                Graphics2D g = image.createGraphics();
                g.setFont(new Font("Arial", Font.BOLD, Math.max(40, image.getWidth() / 10)));
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0, Math.min(1, opacity))));
                g.setColor(overlay);
                int textWidth = g.getFontMetrics().stringWidth(text);
                int textHeight = g.getFontMetrics().getHeight();
                int x = (image.getWidth() - textWidth) / 2;
                int y = (image.getHeight() + textHeight) / 2;
                g.rotate(Math.toRadians(-45), image.getWidth() / 2.0, image.getHeight() / 2.0);
                g.drawString(text, x, y);
                g.dispose();
                PDImageXObject img = JPEGFactory.createFromImage(target, image, 0.85f);
                PDPage newPage = new PDPage(box);
                target.addPage(newPage);
                try (PDPageContentStream stream = new PDPageContentStream(target, newPage)) {
                    stream.drawImage(img, 0, 0, box.getWidth(), box.getHeight());
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            target.save(out);
            return out.toByteArray();
        }
    }

    private byte[] rotatePdf(byte[] input, int angle, String pages) throws IOException {
        try (PDDocument source = PDDocument.load(input); PDDocument target = new PDDocument()) {
            for (int i = 0; i < source.getNumberOfPages(); i++) {
                PDPage page = source.getPage(i);
                if (pages.equalsIgnoreCase("all") || pagesContainsPage(pages, i + 1)) {
                    page.setRotation((page.getRotation() + angle) % 360);
                }
                target.addPage(page);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            target.save(out);
            return out.toByteArray();
        }
    }

    private boolean pagesContainsPage(String pages, int pageNumber) {
        if (pages.equalsIgnoreCase("all")) {
            return true;
        }
        for (String part : pages.split(",")) {
            try {
                if (Integer.parseInt(part.trim()) == pageNumber) {
                    return true;
                }
            } catch (NumberFormatException e) {
                // ignore invalid values
            }
        }
        return false;
    }

    private Map<String, Object> extractInfo(byte[] input, String filename) throws IOException {
        try (PDDocument doc = PDDocument.load(input)) {
            Map<String, Object> info = new HashMap<>();
            info.put("filename", filename != null ? filename : "");
            info.put("size_kb", Math.round(input.length / 102.4) / 10.0);
            info.put("size_mb", Math.round(input.length / 104857.6) / 100.0);
            info.put("pages", doc.getNumberOfPages());
            info.put("encrypted", doc.isEncrypted());
            PDPageTree pages = doc.getPages();
            if (pages.getCount() > 0) {
                PDRectangle mediaBox = pages.get(0).getMediaBox();
                Map<String, Object> dims = new HashMap<>();
                dims.put("width_mm", Math.round(mediaBox.getWidth() * 25.4f / 72f * 10f) / 10f);
                dims.put("height_mm", Math.round(mediaBox.getHeight() * 25.4f / 72f * 10f) / 10f);
                info.put("page_dims", dims);
            } else {
                info.put("page_dims", null);
            }
            Map<String, String> metadata = new HashMap<>();
            metadata.put("title", doc.getDocumentInformation().getTitle());
            metadata.put("author", doc.getDocumentInformation().getAuthor());
            metadata.put("creator", doc.getDocumentInformation().getCreator());
            metadata.put("producer", doc.getDocumentInformation().getProducer());
            info.put("metadata", metadata);
            return info;
        }
    }

    private byte[] convertToGrayscale(byte[] input, int dpi) throws IOException {
        try (PDDocument source = PDDocument.load(input); PDDocument target = new PDDocument()) {
            PDFRenderer renderer = new PDFRenderer(source);
            for (int i = 0; i < source.getNumberOfPages(); i++) {
                PDPage page = source.getPage(i);
                PDRectangle box = page.getMediaBox();
                BufferedImage image = renderer.renderImageWithDPI(i, dpi);
                BufferedImage gray = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
                Graphics2D g = gray.createGraphics();
                g.drawImage(image, 0, 0, null);
                g.dispose();
                PDImageXObject img = JPEGFactory.createFromImage(target, gray, 0.85f);
                PDPage newPage = new PDPage(box);
                target.addPage(newPage);
                try (PDPageContentStream stream = new PDPageContentStream(target, newPage)) {
                    stream.drawImage(img, 0, 0, box.getWidth(), box.getHeight());
                }
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            target.save(out);
            return out.toByteArray();
        }
    }

    private Color parseColor(String hex) {
        String value = hex.replace("#", "").trim();
        if (value.length() == 6) {
            try {
                int r = Integer.parseInt(value.substring(0, 2), 16);
                int g = Integer.parseInt(value.substring(2, 4), 16);
                int b = Integer.parseInt(value.substring(4, 6), 16);
                return new Color(r, g, b);
            } catch (NumberFormatException e) {
                // ignore and fall through
            }
        }
        return new Color(136, 136, 136);
    }

    // Utilitaire pour le téléchargement
    private ResponseEntity<byte[]> downloadFile(byte[] content, String name, MediaType type) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + name)
                .contentType(type)
                .body(content);
    }
}
