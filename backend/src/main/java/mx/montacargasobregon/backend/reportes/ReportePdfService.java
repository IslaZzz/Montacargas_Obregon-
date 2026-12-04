package mx.montacargasobregon.backend.reportes;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.Image;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfTemplate;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import mx.montacargasobregon.backend.reportes.ReporteEquipos.PorCategoria;
import mx.montacargasobregon.backend.reportes.ReporteRentas.EquipoMasRentado;
import mx.montacargasobregon.backend.reportes.ReporteRentas.PorMes;

/**
 * Arma los PDF de los reportes (Figma OHU-23): encabezado, tabla de datos, tabla de detalle y una gráfica de barras.
 * Sigue los colores y tablas de la carta responsiva.
 */
@Service
public class ReportePdfService {

    private static final Locale ES_MX = Locale.forLanguageTag("es-MX");
    private static final DateTimeFormatter FECHA_LARGA = DateTimeFormatter.ofPattern("d 'DE' MMMM 'DE' yyyy", ES_MX);

    // Mismos colores que la carta y la cotización
    private static final Color AZUL = new Color(0x0F3D4C);
    private static final Color TEXTO = new Color(0x2E2D37);
    private static final Color FONDO_ETIQUETA = new Color(0xF0F1EA);
    private static final Color BORDE = new Color(0x9AA9AE);
    private static final Color GUIA = new Color(0xD9DDD6);
    // Barras de los meses que solo están como contexto (F-90)
    private static final Color CONTEXTO = new Color(0xB7C6CB);

    private static final Font TITULO = new Font(Font.HELVETICA, 16, Font.BOLD, AZUL);
    private static final Font MARCA = new Font(Font.HELVETICA, 10, Font.BOLD, AZUL);
    private static final Font PEQUENA = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, TEXTO);
    private static final Font ETIQUETA = new Font(Font.HELVETICA, 8, Font.BOLD, TEXTO);
    private static final Font DATO = new Font(Font.HELVETICA, 8.5f, Font.NORMAL, TEXTO);
    private static final Font DATO_NEGRITA = new Font(Font.HELVETICA, 8.5f, Font.BOLD, TEXTO);
    private static final Font SECCION = new Font(Font.HELVETICA, 9, Font.BOLD, AZUL);

    /** Una barra de la gráfica. Las que no están resaltadas se pintan más claras. */
    record Barra(String etiqueta, int valor, boolean resaltada) {
        Barra(String etiqueta, int valor) {
            this(etiqueta, valor, true);
        }
    }

    /** @param generadoPor "Laura Gómez · Auxiliar": quién lo generó */
    public byte[] equipos(ReporteEquipos r, Periodo periodo, LocalDate hoy, String generadoPor) {
        return documento((documento, writer) -> {
            documento.add(encabezado("REPORTE DE EQUIPOS - " + periodo.titulo()));

            PdfPTable datos = tablaDatos(2, new float[] {38, 62});
            fila(datos, "FECHA DE GENERACIÓN DEL REPORTE", hoy.format(FECHA_LARGA).toUpperCase(ES_MX));
            fila(datos, "GENERADO POR", generadoPor.toUpperCase(ES_MX));
            fila(datos, "CATEGORÍA", r.categoria() == null ? "TODAS" : r.categoria().toUpperCase(ES_MX));
            fila(datos, "EQUIPOS EN EL REPORTE", equipos(r.total()));
            filaNegrita(datos, "EQUIPOS RENTADOS", equipos(r.rentados()) + " (" + r.ocupacion() + "% de ocupación)");
            filaNegrita(datos, "EQUIPOS INACTIVOS", equipos(r.inactivos()));
            fila(datos, "   DISPONIBLES", equipos(r.disponibles()));
            fila(datos, "   EN MANTENIMIENTO", equipos(r.enMantenimiento()));
            fila(datos, "   FUERA DE SERVICIO", equipos(r.fueraDeServicio()));
            documento.add(datos);
            documento.add(new Paragraph("Rentado: estuvo en una renta al menos un día del periodo. Inactivo: no salió "
                    + "a renta. Fuera de servicio es el estado que el equipo tiene hoy.", PEQUENA));

            documento.add(seccion("CATEGORÍAS MÁS RENTADAS"));
            if (r.categorias().isEmpty()) {
                documento.add(new Paragraph("No hay equipos en el reporte.", PEQUENA));
                return;
            }
            PdfPTable categorias = tablaDatos(4, new float[] {40, 20, 20, 20});
            for (String encabezado : List.of("CATEGORÍA", "RENTADOS", "EQUIPOS", "OCUPACIÓN")) {
                categorias.addCell(etiqueta(encabezado));
            }
            for (PorCategoria c : r.categorias()) {
                categorias.addCell(celda(new Phrase(c.categoria(), DATO)));
                categorias.addCell(celda(new Phrase(String.valueOf(c.rentados()), DATO)));
                categorias.addCell(celda(new Phrase(String.valueOf(c.total()), DATO)));
                categorias.addCell(celda(new Phrase(c.ocupacion() + "%", DATO)));
            }
            documento.add(categorias);

            documento.add(seccion("ESTADÍSTICAS DE CATEGORÍAS: EQUIPOS RENTADOS"));
            documento.add(grafica(writer, r.categorias().stream()
                    .map(c -> new Barra(c.categoria(), c.rentados())).toList()));
        });
    }

    /** @param generadoPor "Laura Gómez · Auxiliar": quién lo generó */
    public byte[] rentas(ReporteRentas r, Periodo periodo, LocalDate hoy, String generadoPor) {
        return documento((documento, writer) -> {
            documento.add(encabezado("REPORTE DE RENTAS - " + periodo.titulo()));

            PdfPTable datos = tablaDatos(2, new float[] {38, 62});
            fila(datos, "FECHA DE GENERACIÓN DEL REPORTE", hoy.format(FECHA_LARGA).toUpperCase(ES_MX));
            fila(datos, "GENERADO POR", generadoPor.toUpperCase(ES_MX));
            filaNegrita(datos, "RENTAS EN EL PERIODO", rentas(r.total()));
            fila(datos, "RENTAS PROGRAMADAS", rentas(r.programadas()));
            fila(datos, "RENTAS EN CURSO", rentas(r.enCurso()));
            fila(datos, "RENTAS FINALIZADAS", rentas(r.finalizadas()));
            fila(datos, "RENTAS CANCELADAS", rentas(r.canceladas()));
            filaNegrita(datos, "EQUIPO MÁS RENTADO", masRentado(r.masRentado()));
            fila(datos, "PAGOS DE CONTRATOS RECIBIDOS", moneda(r.ganancias().pagos()));
            fila(datos, "COBROS POR DAÑOS O REPARACIONES", moneda(r.ganancias().cobros()));
            filaNegrita(datos, "GANANCIAS DEL PERIODO", moneda(r.ganancias().total()));
            documento.add(datos);
            documento.add(new Paragraph("Cuenta las rentas con al menos un día dentro del periodo, según su estado de hoy. "
                    + "Las ganancias son lo cobrado en el periodo, con IVA.", PEQUENA));

            // F-90: tendencia de los últimos meses; el periodo del reporte va en el color fuerte
            PorMes primero = r.porMes().get(0);
            PorMes ultimo = r.porMes().get(r.porMes().size() - 1);
            boolean conContexto = r.porMes().stream().anyMatch(m -> !m.enPeriodo());
            documento.add(seccion("ESTADÍSTICAS: RENTAS QUE INICIARON CADA MES, ÚLTIMOS " + r.porMes().size()
                    + " MESES (" + primero.nombre().toUpperCase(ES_MX) + " A " + ultimo.nombre().toUpperCase(ES_MX)
                    + ")"));
            documento.add(grafica(writer, r.porMes().stream()
                    .map(m -> new Barra(m.nombre(), m.rentas(), m.enPeriodo())).toList()));
            documento.add(new Paragraph(conContexto
                    ? "Las barras oscuras son el periodo del reporte; las claras, los meses anteriores para comparar. "
                    + "No incluye las rentas canceladas."
                    : "No incluye las rentas canceladas.", PEQUENA));
        });
    }

    // ===== Documento =====

    private interface Contenido {
        void agregar(Document documento, PdfWriter writer) throws Exception;
    }

    private static byte[] documento(Contenido contenido) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        Document documento = new Document(PageSize.LETTER, 50, 50, 40, 40);
        PdfWriter writer = PdfWriter.getInstance(documento, salida);
        documento.open();
        try {
            contenido.agregar(documento, writer);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo armar el PDF del reporte", e);
        }
        documento.close();
        return salida.toByteArray();
    }

    // Título y empresa, centrados
    private static PdfPTable encabezado(String titulo) {
        PdfPTable tabla = new PdfPTable(1);
        tabla.setWidthPercentage(100);
        PdfPCell celda = new PdfPCell();
        celda.setBorder(Rectangle.NO_BORDER);
        celda.addElement(centrado(new Paragraph(titulo, TITULO)));
        celda.addElement(centrado(new Paragraph("Montacargas Obregón", MARCA)));
        celda.addElement(centrado(new Paragraph("Renta de maquinaria · Cd. Obregón, Sonora", PEQUENA)));
        tabla.addCell(celda);
        return tabla;
    }

    /**
     * Gráfica de barras con guías horizontales; el eje va de 0 a un número redondo.
     * Se dibuja como imagen para que fluya con el resto del documento.
     */
    static Image grafica(PdfWriter writer, List<Barra> barras) throws Exception {
        float ancho = 512;
        float alto = 210;
        float izquierda = 34;
        float abajo = 34;
        float arriba = 14;
        float areaAncho = ancho - izquierda - 6;
        float areaAlto = alto - abajo - arriba;

        BaseFont fuente = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        PdfTemplate t = writer.getDirectContent().createTemplate(ancho, alto);

        int maximo = barras.stream().mapToInt(Barra::valor).max().orElse(0);
        int escala = escala(maximo);

        // Guías y números del eje
        for (int i = 0; i <= 4; i++) {
            float y = abajo + areaAlto * i / 4;
            t.setColorStroke(i == 0 ? BORDE : GUIA);
            t.setLineWidth(i == 0 ? 0.8f : 0.5f);
            t.moveTo(izquierda, y);
            t.lineTo(izquierda + areaAncho, y);
            t.stroke();
            texto(t, fuente, 7, PdfContentByte.ALIGN_RIGHT, String.valueOf(escala * i / 4), izquierda - 4, y - 2.5f);
        }

        // Barras, con su valor arriba y su nombre abajo
        float hueco = areaAncho / Math.max(1, barras.size());
        float anchoBarra = Math.min(hueco * 0.6f, 48);
        for (int i = 0; i < barras.size(); i++) {
            Barra barra = barras.get(i);
            float centro = izquierda + hueco * i + hueco / 2;
            float altura = areaAlto * barra.valor() / escala;
            if (altura > 0) {
                t.setColorFill(barra.resaltada() ? AZUL : CONTEXTO);
                t.rectangle(centro - anchoBarra / 2, abajo, anchoBarra, altura);
                t.fill();
            }
            texto(t, fuente, 7.5f, PdfContentByte.ALIGN_CENTER, String.valueOf(barra.valor()), centro,
                    abajo + altura + 3);
            texto(t, fuente, 7, PdfContentByte.ALIGN_CENTER, recortar(barra.etiqueta(), hueco), centro, abajo - 12);
        }

        Image imagen = Image.getInstance(t);
        imagen.setAlignment(Element.ALIGN_CENTER);
        imagen.setSpacingBefore(6);
        return imagen;
    }

    /** Número redondo para el tope del eje: 4, 8, 12… hasta 20 y luego múltiplos de 10, 20, 50… */
    static int escala(int maximo) {
        if (maximo <= 4) {
            return 4;
        }
        int paso = 1;
        while (maximo > paso * 4 * 10) {
            paso *= 10;
        }
        for (int multiplo : new int[] {1, 2, 5, 10}) {
            int tope = paso * multiplo * 4;
            if (tope >= maximo) {
                return tope;
            }
        }
        return paso * 40;
    }

    // Recorta el nombre si no cabe debajo de su barra
    private static String recortar(String texto, float espacio) {
        int caben = Math.max(4, (int) (espacio / 4));
        return texto.length() <= caben ? texto : texto.substring(0, caben - 1) + "…";
    }

    private static void texto(PdfTemplate t, BaseFont fuente, float tamano, int alineacion, String texto,
                              float x, float y) {
        t.beginText();
        t.setColorFill(TEXTO);
        t.setFontAndSize(fuente, tamano);
        t.showTextAligned(alineacion, texto, x, y, 0);
        t.endText();
    }

    // ===== Piezas (como en la carta) =====

    private static String equipos(int n) {
        return n + (n == 1 ? " EQUIPO" : " EQUIPOS");
    }

    // "$12,345.60"
    static String moneda(BigDecimal monto) {
        return NumberFormat.getCurrencyInstance(ES_MX).format(monto); // NumberFormat no se comparte entre hilos
    }

    private static String rentas(int n) {
        return n + (n == 1 ? " RENTA" : " RENTAS");
    }

    // "MC-07 · TOYOTA 8FGU25 (3 RENTAS)"; si otros empatan: "… Y 2 EQUIPOS MÁS CON LAS MISMAS RENTAS"
    static String masRentado(EquipoMasRentado e) {
        if (e == null) {
            return "SIN RENTAS EN EL PERIODO";
        }
        String texto = (e.numeroUnidad() + " · " + e.equipo()).toUpperCase(ES_MX) + " (" + rentas(e.rentas()) + ")";
        if (e.empatados() > 0) {
            texto += " Y " + equipos(e.empatados()) + " MÁS CON LAS MISMAS RENTAS";
        }
        return texto;
    }

    private static Paragraph centrado(Paragraph parrafo) {
        parrafo.setAlignment(Element.ALIGN_CENTER);
        return parrafo;
    }

    private static Paragraph seccion(String titulo) {
        Paragraph parrafo = new Paragraph(titulo, SECCION);
        parrafo.setSpacingBefore(14);
        parrafo.setSpacingAfter(2);
        return parrafo;
    }

    private static PdfPTable tablaDatos(int columnas, float[] anchos) {
        PdfPTable tabla = new PdfPTable(columnas);
        tabla.setWidthPercentage(100);
        tabla.setWidths(anchos);
        tabla.setSpacingBefore(10);
        tabla.setSpacingAfter(4);
        return tabla;
    }

    private static void fila(PdfPTable tabla, String etiqueta, String valor) {
        tabla.addCell(etiqueta(etiqueta));
        tabla.addCell(celda(new Phrase(valor, DATO)));
    }

    private static void filaNegrita(PdfPTable tabla, String etiqueta, String valor) {
        tabla.addCell(etiqueta(etiqueta));
        tabla.addCell(celda(new Phrase(valor, DATO_NEGRITA)));
    }

    private static PdfPCell etiqueta(String texto) {
        PdfPCell celda = celda(new Phrase(texto, ETIQUETA));
        celda.setBackgroundColor(FONDO_ETIQUETA);
        return celda;
    }

    private static PdfPCell celda(Phrase contenido) {
        PdfPCell celda = new PdfPCell(contenido);
        celda.setBorderColor(BORDE);
        celda.setBorderWidth(0.6f);
        celda.setPadding(4);
        celda.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return celda;
    }
}