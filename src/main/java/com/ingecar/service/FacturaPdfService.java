package com.ingecar.service;

import com.ingecar.entity.DetalleServicio;
import com.ingecar.entity.OrdenServicio;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.xhtmlrenderer.pdf.ITextRenderer;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Locale;

/**
 * Convierte la plantilla HTML de factura a PDF con Flying Saucer + OpenPDF.
 */
@Service
public class FacturaPdfService {

    private final SpringTemplateEngine templateEngine;

    public FacturaPdfService(SpringTemplateEngine templateEngine) {
        this.templateEngine = templateEngine;
    }

    public byte[] generarFacturaPdf(OrdenServicio orden, List<DetalleServicio> detalles) {
        double subtotal = orden.getCostoTotal() != null
                ? orden.getCostoTotal()
                : detalles.stream()
                    .mapToDouble(d -> d.getSubtotal() != null ? d.getSubtotal() : 0.0)
                    .sum();
        double igv = subtotal * 0.18;
        double total = subtotal + igv;

        Context context = new Context(Locale.forLanguageTag("es-PE"));
        context.setVariable("orden", orden);
        context.setVariable("detalles", detalles);
        context.setVariable("subtotal", subtotal);
        context.setVariable("igv", igv);
        context.setVariable("total", total);

        String html = templateEngine.process("factura/pdf", context);

        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ITextRenderer renderer = new ITextRenderer();
            renderer.setDocumentFromString(html);
            renderer.layout();
            renderer.createPDF(output);
            return output.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar la factura PDF de la orden "
                    + orden.getIdOrden(), e);
        }
    }
}
