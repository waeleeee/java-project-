import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import org.apache.poi.sl.usermodel.LineDecoration.DecorationShape;
import org.apache.poi.sl.usermodel.PictureData.PictureType;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.sl.usermodel.ShapeType;
import org.apache.poi.sl.usermodel.StrokeStyle.LineDash;
import org.apache.poi.sl.usermodel.TableCell.BorderEdge;
import org.apache.poi.sl.usermodel.TextParagraph.TextAlign;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.util.Units;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFLineProperties;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.poi.xddf.usermodel.chart.AxisCrosses;
import org.apache.poi.xddf.usermodel.chart.AxisPosition;
import org.apache.poi.xddf.usermodel.chart.ChartTypes;
import org.apache.poi.xddf.usermodel.chart.LegendPosition;
import org.apache.poi.xddf.usermodel.chart.MarkerStyle;
import org.apache.poi.xddf.usermodel.chart.XDDFDataSourcesFactory;
import org.apache.poi.xddf.usermodel.chart.XDDFLineChartData;
import org.apache.poi.xslf.usermodel.*;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableCell;
import org.openxmlformats.schemas.presentationml.x2006.main.CTPicture;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShape;

/**
 * Builds the French defence slides. Run with -Dfile.encoding=UTF-8 and the libraries of target/maintenix/WEB-INF/lib.
 * Arguments: screenshots folder, output.pptx. Diagrams are native shapes, so they can be edited in PowerPoint.
 */
public class Soutenance {
    static final Color INK = new Color(0x14181B), SOFT = new Color(0x56616A), LINE = new Color(0xCBD1D5);
    static final Color PALE = new Color(0xECEEF0), SIGNAL = new Color(0xFF5A1F), DEEP = new Color(0xB93A08);
    static final Color WARM = new Color(0xFFE9E0), WHITE = Color.WHITE, GREEN = new Color(0x1B7F4B), GREEN_PALE = new Color(0xE2F2E9);
    static final XMLSlideShow SHOW = new XMLSlideShow();
    static final String HEAD = "+mj-lt";
    static String shots;
    static int count;
    static boolean demo;
    static XSLFSlide s;

    /** French typography: non-breaking spaces before double punctuation and inside quotation marks. */
    static String fr(String text) {
        return text.replaceAll(" ([:;?!%»])", "\u00a0$1").replace("« ", "«\u00a0").replace("'", "’");
    }

    static void theme() {
        XSLFTheme theme = SHOW.getSlideMasters().get(0).getTheme();
        var elements = theme.getXmlObject().getThemeElements();
        elements.getFontScheme().getMajorFont().getLatin().setTypeface("Bahnschrift");
        elements.getFontScheme().getMinorFont().getLatin().setTypeface("Calibri");
        var c = elements.getClrScheme();
        c.setName("MAINTENIX");
        colour(c.getDk1(), 0x14181B);
        colour(c.getDk2(), 0x56616A);
        colour(c.getLt2(), 0xECEEF0);
        colour(c.getAccent1(), 0xFF5A1F);
        colour(c.getAccent2(), 0x14181B);
        colour(c.getAccent3(), 0x1B7F4B);
        colour(c.getAccent4(), 0x8A97A0);
        colour(c.getAccent5(), 0xB93A08);
        colour(c.getAccent6(), 0xCBD1D5);
        // Titles get their place and style from the layout, so they can be restyled in one place.
        for (XSLFShape shape : layout().getShapes()) {
            if (shape instanceof XSLFTextShape box && box.getTextType() == Placeholder.TITLE) {
                box.setAnchor(new Rectangle2D.Double(44, 24, 872, 56));
                box.setVerticalAlignment(VerticalAlignment.MIDDLE);
                box.setLeftInset(0);
            }
        }
    }

    static void colour(CTColor color, int rgb) {
        if (color.isSetSysClr()) {
            color.unsetSysClr();
        }
        (color.isSetSrgbClr() ? color.getSrgbClr() : color.addNewSrgbClr())
                .setVal(new byte[] {(byte) (rgb >> 16), (byte) (rgb >> 8), (byte) rgb});
    }

    static XSLFSlideLayout layout() {
        return SHOW.getSlideMasters().get(0).getLayout(SlideLayout.TITLE_ONLY);
    }

    static void slide(String title, String notes) {
        s = SHOW.createSlide(layout());
        XSLFTextShape box = s.getPlaceholder(0);
        for (XSLFShape shape : s.getShapes().toArray(new XSLFShape[0])) {
            if (shape != box) {
                s.removeShape(shape);
            }
        }
        box.clearText();
        write(box, title, 32, INK, true, TextAlign.LEFT, HEAD);
        count++;
        text("MAINTENIX · Wael Riahi" + (demo ? " · Données de démonstration" : ""), 44, 512, 400, 18, 11, SOFT);
        align(text(String.valueOf(count), 816, 512, 100, 18, 11, SOFT), TextAlign.RIGHT);
        for (XSLFTextShape shape : SHOW.getNotesSlide(s).getPlaceholders()) {
            if (shape.getTextType() == Placeholder.BODY) {
                shape.setText(fr(notes));
            }
        }
    }

    static void dark() {
        var background = s.getXmlObject().getCSld().addNewBg().addNewBgPr();
        background.addNewSolidFill().addNewSrgbClr().setVal(new byte[] {0x14, 0x18, 0x1B});
        background.addNewEffectLst();
    }

    static void place(XSLFTextShape box, double x, double y, double w, double h) {
        var position = ((CTShape) box.getXmlObject()).getSpPr().addNewXfrm(); // own position, not the one of the layout
        position.addNewOff().setX(Units.toEMU(x));
        position.getOff().setY(Units.toEMU(y));
        position.addNewExt().setCx(Units.toEMU(w));
        position.getExt().setCy(Units.toEMU(h));
    }

    /** Lines separated by \n; **...** is bold; "- " starts a bullet. */
    static void write(XSLFTextShape box, String content, double size, Color colour, boolean bold, TextAlign align, String font) {
        for (String line : fr(content).split("\n", -1)) {
            XSLFTextParagraph p = box.addNewTextParagraph();
            p.setTextAlign(align);
            boolean bullet = line.startsWith("- ");
            if (bullet) {
                p.setBullet(true);
                p.setBulletCharacter("•");
                p.setLeftMargin(16.0);
                p.setIndent(-16.0);
                p.setSpaceBefore(-7.0);
                line = line.substring(2);
            }
            String[] parts = line.split("\\*\\*", -1);
            for (int i = 0; i < parts.length; i++) {
                if (!parts[i].isEmpty()) {
                    XSLFTextRun run = p.addNewTextRun();
                    run.setText(parts[i]);
                    run.setFontSize(size);
                    run.setFontColor(colour);
                    run.setBold(bold || i % 2 == 1);
                    if (font != null) {
                        run.setFontFamily(font);
                    }
                    ((CTRegularTextRun) run.getXmlObject()).getRPr().setLang("fr-FR");
                }
            }
        }
    }

    static XSLFTextBox text(String content, double x, double y, double w, double h, double size, Color colour) {
        return text(content, x, y, w, h, size, colour, false, null);
    }

    static XSLFTextBox head(String content, double x, double y, double w, double h, double size, Color colour) {
        return text(content, x, y, w, h, size, colour, true, HEAD);
    }

    static XSLFTextBox text(String content, double x, double y, double w, double h, double size, Color colour, boolean bold, String font) {
        XSLFTextBox box = s.createTextBox();
        box.setAnchor(new Rectangle2D.Double(x, y, w, h));
        inset(box, 0, 0);
        box.setVerticalAlignment(VerticalAlignment.TOP);
        box.clearText();
        write(box, content, size, colour, bold, TextAlign.LEFT, font);
        return box;
    }

    static void inset(XSLFTextShape box, double side, double top) {
        box.setLeftInset(side);
        box.setRightInset(side);
        box.setTopInset(top);
        box.setBottomInset(top);
    }

    static <T extends XSLFTextShape> T align(T box, TextAlign align) {
        box.getTextParagraphs().forEach(p -> p.setTextAlign(align));
        return box;
    }

    static XSLFAutoShape shape(ShapeType type, String content, double x, double y, double w, double h, double size, Color fill, Color line, Color colour) {
        XSLFAutoShape box = s.createAutoShape();
        box.setShapeType(type);
        box.setAnchor(new Rectangle2D.Double(x, y, w, h));
        box.setFillColor(fill);
        box.setLineColor(line);
        if (line != null) {
            box.setLineWidth(1.25);
        }
        inset(box, 6, 2);
        box.setVerticalAlignment(VerticalAlignment.MIDDLE);
        box.clearText();
        write(box, content, size, colour, false, TextAlign.CENTER, null);
        if (type == ShapeType.ROUND_RECT) {
            var geometry = ((CTShape) box.getXmlObject()).getSpPr().getPrstGeom();
            var values = geometry.isSetAvLst() ? geometry.getAvLst() : geometry.addNewAvLst();
            var guide = values.sizeOfGdArray() > 0 ? values.getGdArray(0) : values.addNewGd();
            guide.setName("adj");
            guide.setFmla("val " + Math.min(50000, (int) (6 * 100000 / Math.min(w, h))));
        }
        return box;
    }

    static XSLFAutoShape box(String content, double x, double y, double w, double h, double size, Color fill, Color line, Color colour) {
        return shape(ShapeType.ROUND_RECT, content, x, y, w, h, size, fill, line, colour);
    }

    static XSLFAutoShape card(String content, double x, double y, double w, double h, double size, Color fill, Color colour) {
        XSLFAutoShape box = align(box(content, x, y, w, h, size, fill, null, colour), TextAlign.LEFT);
        inset(box, 18, 12);
        box.setVerticalAlignment(VerticalAlignment.TOP);
        return box;
    }

    static XSLFConnectorShape line(double x1, double y1, double x2, double y2, Color colour, double width, boolean dashed, DecorationShape end) {
        XSLFConnectorShape line = s.createConnector();
        line.setAnchor(new Rectangle2D.Double(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1), Math.abs(y2 - y1)));
        line.setFlipHorizontal(x2 < x1);
        line.setFlipVertical(y2 < y1);
        line.setLineColor(colour);
        line.setLineWidth(width);
        if (dashed) {
            line.setLineDash(LineDash.DASH);
        }
        if (end != null) {
            line.setLineTailDecoration(end);
        }
        return line;
    }

    static void arrow(double x1, double y1, double x2, double y2) {
        line(x1, y1, x2, y2, SOFT, 1.5, false, DecorationShape.TRIANGLE);
    }

    static void label(String content, double x, double y, double w, double size, Color colour, TextAlign align) {
        align(text(content, x, y, w, size * 1.3, size, colour), align);
    }

    /** UML actor; x is the middle, y the top of the head. */
    static void actor(String name, double x, double y, Color colour) {
        List<XSLFShape> parts = new ArrayList<>();
        XSLFAutoShape head = shape(ShapeType.ELLIPSE, "", x - 9, y, 18, 18, 8, WHITE, colour, colour);
        head.setLineWidth(2);
        line(x, y + 18, x, y + 42, colour, 2, false, null);
        line(x - 16, y + 27, x + 16, y + 27, colour, 2, false, null);
        line(x, y + 42, x - 13, y + 60, colour, 2, false, null);
        line(x, y + 42, x + 13, y + 60, colour, 2, false, null);
        align(text(name, x - 65, y + 63, 130, 20, 15, INK, true, null), TextAlign.CENTER);
    }

    /** Fits a picture in a frame, aligned to the top left. Crop in pixels: x, y, width, height; null keeps everything. */
    static double[] picture(String name, int[] crop, String description, double x, double y, double w, double h) throws IOException {
        BufferedImage image = ImageIO.read(new File(shots, name));
        if (crop != null) {
            image = image.getSubimage(crop[0], crop[1], Math.min(crop[2], image.getWidth() - crop[0]), Math.min(crop[3], image.getHeight() - crop[1]));
        }
        double scale = Math.min(w / image.getWidth(), h / image.getHeight());
        double width = image.getWidth() * scale, height = image.getHeight() * scale;
        int pixels = (int) Math.min(image.getWidth(), width * 2.9);
        BufferedImage plain = new BufferedImage(pixels, (int) Math.round(pixels * height / width), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = plain.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(image, 0, 0, plain.getWidth(), plain.getHeight(), Color.WHITE, null);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        var writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ImageWriteParam quality = writer.getDefaultWriteParam();
        quality.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        quality.setCompressionQuality(0.93f);
        try (var out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(plain, null, null), quality);
        }
        XSLFPictureShape shape = s.createPicture(SHOW.addPicture(bytes.toByteArray(), PictureType.JPEG));
        shape.setAnchor(new Rectangle2D.Double(x, y, width, height));
        ((CTPicture) shape.getXmlObject()).getNvPicPr().getCNvPr().setDescr(fr(description));
        shape.setLineColor(LINE);
        shape.setLineWidth(1);
        return new double[] {width, height};
    }

    static void caption(String content, double x, double y, double w) {
        text(content, x, y, w, 22, 15, INK);
    }

    static void table(String[][] content, double[] widths, double x, double y, double rowHeight, double size, boolean header) {
        XSLFTable table = s.createTable();
        table.setAnchor(new Rectangle2D.Double(x, y, 872, rowHeight * content.length));
        for (int r = 0; r < content.length; r++) {
            XSLFTableRow row = table.addRow();
            row.setHeight(rowHeight);
            for (int c = 0; c < content[r].length; c++) {
                XSLFTableCell cell = row.addCell();
                cell.clearText();
                boolean strong = header && r == 0;
                write(cell, content[r][c], size, strong ? WHITE : INK, strong || c == 0, TextAlign.LEFT, null);
                var body = ((CTTableCell) cell.getXmlObject()).getTxBody();
                if (body.getBodyPr() == null) {
                    body.addNewBodyPr();
                }
                cell.setVerticalAlignment(VerticalAlignment.MIDDLE);
                cell.setFillColor(strong ? INK : c == 0 && !header ? PALE : WHITE);
                cell.setBorderColor(BorderEdge.bottom, LINE);
                cell.setBorderWidth(BorderEdge.bottom, 1);
            }
        }
        for (int c = 0; c < widths.length; c++) {
            table.setColumnWidth(c, widths[c]);
        }
    }

    public static void main(String[] args) throws Exception {
        shots = args[0];
        SHOW.setPageSize(new java.awt.Dimension(960, 540));
        SHOW.getProperties().getCoreProperties().setTitle("MAINTENIX : gestion intelligente de la maintenance");
        SHOW.getProperties().getCoreProperties().setCreator("Wael Riahi");
        theme();
        opening();
        analysis();
        design();
        demo = true;
        pages();
        demo = false;
        results();
        try (FileOutputStream out = new FileOutputStream(args[1])) {
            SHOW.write(out);
        }
        System.out.println(SHOW.getSlides().size() + " slides, " + Files.size(new File(args[1]).toPath()) / 1024 + " KB");
    }

    static void opening() throws IOException {
        slide("MAINTENIX", "Bonjour. Je m'appelle Wael Riahi, étudiant à iTeam University. Je vous présente MAINTENIX, une application web de gestion de la maintenance qui apprend des réparations déjà faites. (30 secondes)");
        for (XSLFShape shape : s.getShapes().toArray(new XSLFShape[0])) {
            if (shape != s.getPlaceholder(0)) {
                s.removeShape(shape);
            }
        }
        dark();
        XSLFTextShape title = s.getPlaceholder(0);
        place(title, 60, 128, 440, 84);
        title.clearText();
        write(title, "MAINTENIX", 60, WHITE, true, TextAlign.LEFT, HEAD);
        text("La maintenance qui apprend de chaque réparation", 60, 214, 420, 70, 24, new Color(0xFF8A5C));
        text("**Wael Riahi**\nÉtudiant à iTeam University\nAnnée universitaire 2026-2027", 60, 336, 420, 90, 19, WHITE);
        text("Projet académique · Module : Gestion de la connaissance incertaine", 60, 452, 420, 44, 15, new Color(0xB9C2C9));
        picture("machine.jpg", null, "Compresseur d'air orange", 520, 105, 380, 330);

        slide("Plan de la présentation", "Annoncer les cinq parties. La démonstration en direct peut se faire pendant la partie 4. (30 secondes)");
        String[][] parts = {{"1", "Contexte", "Le problème et la solution proposée"}, {"2", "Analyse", "Acteurs et cas d'utilisation"},
                {"3", "Conception", "Séquence, états, classes, architecture"}, {"4", "Réalisation", "Les pages de l'application"},
                {"5", "Évaluation", "Raisonnement, résultats, tests et limites"}};
        for (int i = 0; i < 5; i++) {
            double y = 104 + i * 78;
            XSLFAutoShape number = shape(ShapeType.ELLIPSE, "**" + parts[i][0] + "**", 44, y, 52, 52, 22, INK, null, WHITE);
            inset(number, 0, 0);
            head(parts[i][1], 122, y + 9, 240, 34, 25, INK);
            text(parts[i][2], 372, y + 13, 540, 30, 20, SOFT);
        }

        slide("Le savoir des techniciens se perd", "Quand un technicien part, son expérience part avec lui. Dans une application classique, on sait qui a réparé, mais pas comment, ni si la panne est revenue. Un taux de 100 % peut venir d'une seule réparation jamais vérifiée. (1 minute)");
        String[][] problems = {{"On répète les mêmes erreurs", "Une réparation qui n'a pas tenu est refaite par un autre technicien."},
                {"On ne sait pas comment", "L'historique dit qui a réparé et quand, mais pas de quelle façon."},
                {"On croit trop vite", "« 100 % de réussite » peut vouloir dire une seule réparation, que personne n'a vérifiée."}};
        for (int i = 0; i < 3; i++) {
            card("", 44 + i * 298, 112, 276, 210, 18, i == 2 ? WARM : PALE, INK);
            head(problems[i][0], 62 + i * 298, 130, 240, 66, 23, i == 2 ? DEEP : INK);
            text(problems[i][1], 62 + i * 298, 204, 240, 110, 18, INK);
        }
        text("**Question du projet**", 44, 358, 872, 28, 18, DEEP);
        text("Comment réutiliser l'expérience des techniciens, tout en montrant ce que l'on ne sait pas encore ?", 44, 386, 820, 70, 25, INK, true, HEAD);

        slide("Chaque réparation aide la suivante", "Suivre le cycle dans l'ordre. Le point clé est l'étape 4 : le technicien ne peut pas terminer sans expliquer. L'étape 5 évite de transformer une réparation non vérifiée en vérité. (1 minute)");
        String[][] cycle = {{"Signaler", "L'employé décrit la panne"}, {"Planifier", "Le responsable choisit le technicien"},
                {"Réparer", "L'assistant propose une cause et des étapes"}, {"Expliquer", "Le technicien dit comment il a réparé"},
                {"Valider", "Le résultat est observé puis confirmé"}};
        for (int i = 0; i < 5; i++) {
            double x = 44 + i * 179;
            boolean key = i == 2 || i == 3;
            XSLFAutoShape step = align(box("", x, 130, 156, 156, 18, key ? SIGNAL : INK, null, WHITE), TextAlign.LEFT);
            head(String.valueOf(i + 1), x + 16, 142, 60, 40, 28, key ? INK : new Color(0xFF8A5C));
            head(cycle[i][0], x + 16, 182, 130, 30, 21, key ? INK : WHITE);
            text(cycle[i][1], x + 16, 212, 130, 64, 15, key ? INK : new Color(0xDDE2E6));
            if (i < 4) {
                arrow(x + 158, 208, x + 177, 208);
            }
        }
        line(838, 288, 838, 336, SIGNAL, 2.25, false, null);
        line(838, 336, 480, 336, SIGNAL, 2.25, false, null);
        line(480, 336, 480, 290, SIGNAL, 2.25, false, DecorationShape.TRIANGLE);
        align(text("**La base de connaissances grandit**", 490, 342, 340, 26, 17, DEEP), TextAlign.CENTER);
        text("MAINTENIX est une application web complète : demandes, planning, machines, maintenance préventive, rapports, et surtout une mémoire des réparations.", 44, 410, 860, 64, 20, INK);
    }

    static void analysis() {
        slide("Quatre acteurs, chacun avec son espace", "Chaque rôle voit seulement ses pages. L'administrateur possède aussi les droits du responsable. Un technicien ou un responsable peut en plus être désigné expert d'un type de machine. (45 secondes)");
        String[][] actors = {{"Employé", "Signale une panne, suit sa demande, dit si la machine marche encore."},
                {"Technicien", "Répare avec l'assistant, ajoute des photos, explique sa réparation."},
                {"Responsable", "Approuve, affecte, planifie, valide les résultats, lit les rapports."},
                {"Administrateur", "Fait tout cela et gère les comptes, les machines et les paramètres."}};
        for (int i = 0; i < 4; i++) {
            double x = 44 + i * 222;
            box("", x, 112, 206, 262, 16, i == 1 ? WARM : PALE, null, INK);
            actorFigure(x + 103, 136, i == 1 ? DEEP : INK);
            align(head(actors[i][0], x + 8, 226, 190, 30, 20, INK), TextAlign.CENTER);
            align(text(actors[i][1], x + 16, 264, 174, 120, 16, INK), TextAlign.CENTER);
        }
        text("**Expert** : ce n'est pas un rôle, mais une qualification donnée par type de machine. L'expert donne son avis sur les solutions et aide à valider.", 44, 402, 872, 56, 18, INK);

        slide("Diagramme de cas d'utilisation général", "Lire par acteur. À gauche ceux qui vivent la panne, à droite ceux qui organisent. La flèche à triangle vide signifie que l'administrateur hérite du responsable. Tous les cas demandent une connexion. (1 min 30)");
        XSLFAutoShape system = shape(ShapeType.RECT, "", 184, 88, 592, 414, 12, null, INK, INK);
        system.setLineWidth(1.5);
        align(text("**MAINTENIX**", 184, 92, 592, 18, 13, INK), TextAlign.CENTER);
        String[] left = {"Signaler une panne", "Suivre ou annuler sa demande", "Confirmer le résultat", "Consulter son planning",
                "Diagnostiquer la panne", "Interroger l'assistant", "Ajouter des photos", "Expliquer et terminer"};
        String[] right = {"Approuver ou refuser", "Affecter et planifier", "Gérer le préventif", "Valider les résultats",
                "Publier les solutions", "Exporter les rapports", "Gérer les utilisateurs", "Gérer les machines", "Paramétrer l'application"};
        actor("Employé", 82, 120, INK);
        actor("Technicien", 82, 318, INK);
        actor("Responsable", 878, 168, INK);
        actor("Administrateur", 878, 390, INK);
        for (int i = 0; i < left.length; i++) {
            double y = 112 + i * 48.5;
            line(102, i < 3 ? 148 : 346, 206, y + 19, SOFT, 1, false, null);
            useCase(left[i], 206, y, 254, 38, i >= 5 ? WARM : WHITE);
        }
        for (int i = 0; i < right.length; i++) {
            double y = 112 + i * 43;
            line(858, i < 6 ? 196 : 418, 754, y + 17.5, SOFT, 1, false, null);
            useCase(right[i], 500, y, 254, 35, WHITE);
        }
        generalisation(878, 388, 878, 256);
        text("En orange : le cœur du projet", 44, 480, 136, 20, 11, DEEP);

        slide("Cas détaillé : réparer une machine", "« include » : toujours exécuté. « extend » : possible, selon le besoin. Montrer que l'explication est obligatoire, alors que l'assistant et les photos restent au choix du technicien. (1 minute)");
        XSLFAutoShape frame = shape(ShapeType.RECT, "", 170, 92, 746, 308, 12, null, INK, INK);
        frame.setLineWidth(1.5);
        actor("Technicien", 92, 206, INK);
        line(112, 238, 200, 238, SOFT, 1.25, false, null);
        useCase("**Réaliser une intervention**", 200, 208, 216, 60, SIGNAL);
        useCase("S'authentifier", 220, 106, 176, 44, WHITE);
        dependency(308, 208, 308, 150, "« include »", 314, 168);
        useCase("Interroger l'assistant", 470, 106, 196, 46, WHITE);
        dependency(500, 148, 396, 214, "« extend »", 452, 178);
        useCase("Ajouter des photos", 470, 216, 196, 46, WHITE);
        dependency(470, 239, 416, 239, "« extend »", 420, 220);
        useCase("**Expliquer la réparation**", 470, 326, 196, 52, WARM);
        dependency(388, 262, 486, 334, "« include »", 446, 290);
        useCase("Comparer aux\npannes passées", 738, 100, 164, 58, WHITE);
        dependency(666, 129, 738, 129, "« include »", 674, 111);
        useCase("Enrichir la base\nde connaissances", 738, 323, 164, 58, WARM);
        dependency(666, 352, 738, 352, "« include »", 674, 334);
        text("**Règle métier :** une réparation ne peut pas être terminée sans explication. C'est ainsi que l'application apprend.", 44, 424, 872, 50, 18, INK);

        slide("Scénario du cas « Terminer une réparation »", "Ne pas lire tout le tableau. Insister sur le scénario alternatif : si le rapport est incomplet, le travail reste ouvert. (45 secondes)");
        table(new String[][] {{"Acteur", "Technicien affecté à l'intervention"},
                {"Précondition", "Le technicien est connecté et l'intervention est « En cours »"},
                {"Scénario nominal", "1. Il choisit une réparation connue, ou décrit la cause et les étapes\n2. Il indique le résultat et le contrôle effectué\n3. Le système enregistre tout dans une seule transaction\n4. La demande passe à « Terminée » et le demandeur est informé"},
                {"Scénario alternatif", "Rapport incomplet : message d'erreur, rien n'est enregistré, le travail reste ouvert"},
                {"Postcondition", "La réparation entre en période d'observation ; une nouvelle solution reste en brouillon jusqu'à sa publication"}},
                new double[] {190, 682}, 44, 104, 56, 17, false);
    }

    static void actorFigure(double x, double y, Color colour) {
        XSLFAutoShape head = shape(ShapeType.ELLIPSE, "", x - 12, y, 24, 24, 8, WHITE, colour, colour);
        head.setLineWidth(2.5);
        line(x, y + 24, x, y + 54, colour, 2.5, false, null);
        line(x - 20, y + 35, x + 20, y + 35, colour, 2.5, false, null);
        line(x, y + 54, x - 16, y + 76, colour, 2.5, false, null);
        line(x, y + 54, x + 16, y + 76, colour, 2.5, false, null);
    }

    static void useCase(String name, double x, double y, double w, double h, Color fill) {
        inset(shape(ShapeType.ELLIPSE, name, x, y, w, h, 14, fill, INK, INK), 0, 0);
    }

    static void dependency(double x1, double y1, double x2, double y2, String name, double labelX, double labelY) {
        line(x1, y1, x2, y2, SOFT, 1.25, true, DecorationShape.ARROW);
        text(name, labelX, labelY, 70, 16, 12, SOFT);
    }

    /** UML inheritance: a line that ends with an empty triangle. */
    static void generalisation(double x1, double y1, double x2, double y2) {
        line(x1, y1, x2, y2 + 12, INK, 1.5, false, null);
        shape(ShapeType.TRIANGLE, "", x2 - 8, y2, 16, 13, 8, WHITE, INK, INK);
    }

    static void design() {
        slide("Diagramme de séquence : interroger l'assistant", "Exemple réel : le technicien écrit qu'il entend un sifflement près de la sortie. Le signe est reconnu, enregistré, puis le classement est recalculé avant de répondre. Tout se passe sur notre serveur, aucune donnée ne sort. (1 minute)");
        String[] names = {"Technicien", "Intervention\nServlet", "Assistant\nDialogue", "Repair\nAssistant", "PostgreSQL"};
        double[] x = {110, 295, 480, 665, 850};
        for (int i = 0; i < 5; i++) {
            box("**" + names[i].replace("\n", "**\n**") + "**", x[i] - 62, 92, 124, 42, 14, i == 0 ? WHITE : i == 4 ? PALE : INK, INK, i == 0 || i == 4 ? INK : WHITE);
            line(x[i], 134, x[i], 496, LINE, 1.25, true, null);
        }
        double[][] active = {{295, 158, 314}, {480, 186, 264}, {665, 210, 50}, {665, 356, 44}};
        for (double[] a : active) {
            shape(ShapeType.RECT, "", a[0] - 5, a[1], 10, a[2], 8, WARM, SIGNAL, INK);
        }
        message(x, 0, 1, 166, "« Sifflement à la sortie »", false);
        message(x, 1, 2, 194, "answer(message)", false);
        message(x, 2, 3, 218, "advise(demande)", false);
        message(x, 3, 4, 232, "cas déjà résolus", false);
        message(x, 3, 2, 258, "causes classées", true);
        message(x, 2, 2, 276, "reconnaît le signe", false);
        message(x, 2, 4, 330, "enregistre le symptôme", false);
        message(x, 2, 3, 364, "advise(demande)", false);
        message(x, 3, 2, 396, "nouveau classement", true);
        message(x, 2, 1, 440, "réponse + contrôle suivant", true);
        message(x, 1, 0, 468, "page mise à jour", true);

        slide("Diagramme d'états d'une demande", "Le chemin normal est en haut. Une demande peut être annulée jusqu'à l'affectation ; une fois la réparation commencée, elle doit aller jusqu'au bout. La condition entre crochets est la règle la plus importante. (45 secondes)");
        shape(ShapeType.ELLIPSE, "", 44, 176, 18, 18, 8, INK, null, INK);
        arrow(62, 185, 84, 185);
        state("Nouvelle", 84, 160, PALE);
        state("Approuvée", 262, 160, PALE);
        state("Affectée", 440, 160, PALE);
        state("En cours", 618, 160, WARM);
        state("Terminée", 796, 160, GREEN_PALE);
        transition(204, 185, 262, 185, "approuver", 198, 140, 72);
        transition(382, 185, 440, 185, "affecter", 375, 140, 72);
        transition(560, 185, 618, 185, "démarrer", 553, 140, 72);
        transition(738, 185, 796, 185, "terminer", 731, 140, 72);
        align(text("**[réparation expliquée]**", 680, 116, 174, 18, 13, DEEP), TextAlign.CENTER);
        state("En attente", 84, 282, PALE);
        transition(144, 210, 144, 282, "mettre en attente", 30, 236, 108);
        transition(204, 300, 290, 212, "approuver", 252, 262, 80);
        state("Refusée", 84, 404, WHITE);
        transition(144, 332, 144, 404, "refuser", 82, 358, 56);
        line(84, 196, 30, 196, SOFT, 1.5, false, null);
        line(30, 196, 30, 429, SOFT, 1.5, false, null);
        line(30, 429, 84, 429, SOFT, 1.5, false, DecorationShape.TRIANGLE);
        state("Annulée", 440, 404, WHITE);
        arrow(204, 316, 440, 416);
        arrow(330, 210, 470, 404);
        arrow(500, 210, 500, 404);
        text("annuler", 508, 300, 80, 18, 13, SOFT);
        text("Une demande « Nouvelle » peut aussi être annulée.", 440, 462, 330, 20, 13, SOFT);
        card("**Après « Terminée »**\nLe résultat reste en observation. Il faut une confirmation pour compter comme un succès.", 640, 288, 276, 132, 17, GREEN_PALE, INK);

        slide("Diagramme de classes simplifié", "26 entités au total, seules les 12 principales sont montrées. Le centre est l'intervention. En orange, les classes qui portent la connaissance. Une solution traite une cause ; une tentative de réparation applique une solution ; une décision dit si elle a réussi. (1 min 30)");
        double[] cx = {44, 272, 500, 728};
        double[] cy = {92, 232, 372};
        umlClass("Utilisateur", "nom, email\nrôle, spécialité", cx[0], cy[0], WHITE);
        umlClass("Demande", "titre, description\npriorité, statut, échéance", cx[1], cy[0], WHITE);
        umlClass("Machine", "nom, numéro de série\nlieu, état", cx[2], cy[0], WHITE);
        umlClass("TypeMachine", "nom\njours d'observation", cx[3], cy[0], WHITE);
        umlClass("Photo", "étape, légende\nimage", cx[0], cy[1], WHITE);
        umlClass("Intervention", "date prévue, durée\navancement, statut", cx[1], cy[1], PALE);
        umlClass("Observation", "présent ou absent\nobservé par", cx[2], cy[1], WARM);
        umlClass("Symptôme", "nom\nphénomène", cx[3], cy[1], WARM);
        umlClass("Décision", "résultat, preuve\ndécidé par", cx[0], cy[2], WARM);
        umlClass("TentativeRéparation", "résultat immédiat\ncontrôle effectué", cx[1], cy[2], WARM);
        umlClass("Solution", "titre, étapes\nstatut, version", cx[2], cy[2], WARM);
        umlClass("Cause", "nom\ndescription", cx[3], cy[2], WARM);
        across(232, 272, 143, "1", "*");
        across(460, 500, 143, "*", "1");
        across(688, 728, 143, "*", "0..1");
        across(232, 272, 283, "*", "1");
        across(688, 728, 283, "*", "1");
        across(232, 272, 423, "*", "1");
        across(460, 500, 423, "*", "1");
        across(688, 728, 423, "*", "1");
        down(366, 194, 232, "1", "*");
        down(366, 334, 372, "1", "*");
        line(232, 190, 272, 236, INK, 1.25, false, null);
        text("1", 236, 180, 14, 14, 11, INK);
        text("*", 262, 214, 12, 14, 11, INK);
        line(460, 190, 500, 236, INK, 1.25, false, null);
        text("1", 464, 180, 14, 14, 11, INK);
        text("*", 490, 214, 12, 14, 11, INK);
        text("En orange : les classes de la connaissance", 44, 484, 400, 18, 13, DEEP);

        slide("Une architecture en couches, sans framework lourd", "Chaque couche a un seul travail. Le paquet knowledge ne connaît ni la base ni le web : on peut le tester et l'évaluer seul. Même si une page oubliait une règle, la base refuserait une fausse preuve. (1 minute)");
        box("**Navigateur**\nHTML, CSS, JavaScript", 44, 100, 190, 62, 15, WHITE, INK, INK);
        box("**Sécurité**\nsession, rôle, jeton CSRF", 300, 100, 210, 62, 15, INK, null, WHITE);
        box("**Contrôleurs**\nServlets Jakarta", 300, 196, 210, 62, 15, PALE, INK, INK);
        box("**Services**\nrègles métier, transactions", 300, 292, 210, 62, 15, PALE, INK, INK);
        box("**Accès aux données**\nHibernate", 300, 388, 210, 62, 15, PALE, INK, INK);
        box("**Vues JSP**", 44, 196, 190, 62, 15, PALE, INK, INK);
        box("**Connaissance**\ncalculs purs, sans base", 44, 292, 190, 62, 15, WARM, SIGNAL, INK);
        shape(ShapeType.CAN, "**PostgreSQL**\ncontraintes et triggers", 44, 380, 190, 82, 15, INK, null, WHITE);
        arrow(234, 131, 300, 131);
        arrow(405, 162, 405, 196);
        arrow(405, 258, 405, 292);
        arrow(405, 354, 405, 388);
        arrow(300, 227, 234, 227);
        arrow(139, 196, 139, 162);
        arrow(300, 323, 234, 323);
        arrow(300, 419, 234, 419);
        head("Technologies", 560, 100, 356, 30, 22, INK);
        text("- **Java 17**, Servlets et JSP (Jakarta)\n- **Hibernate 6** et **PostgreSQL**\n- **Maven** et **Tomcat 10**\n- **PDFBox** et **Apache POI** pour les exports", 560, 132, 356, 130, 18, INK);
        head("Choix importants", 560, 290, 356, 30, 22, INK);
        text("- Aucun service payant, aucune donnée envoyée à l'extérieur\n- Les triggers de la base refusent un succès sans preuve", 560, 322, 356, 120, 18, INK);
    }

    static void message(double[] x, int from, int to, double y, String name, boolean answer) {
        Color colour = answer ? SOFT : INK;
        if (from == to) {
            line(x[from] + 5, y, x[from] + 34, y, colour, 1.5, false, null);
            line(x[from] + 34, y, x[from] + 34, y + 18, colour, 1.5, false, null);
            line(x[from] + 34, y + 18, x[from] + 5, y + 18, colour, 1.5, false, DecorationShape.TRIANGLE);
            text(name, x[from] + 40, y, 140, 18, 13, INK);
            return;
        }
        double side = to > from ? 1 : -1;
        double start = x[from] + (from == 0 ? 0 : 5 * side), end = x[to] - (to == 0 || to == 4 ? 0 : 5 * side);
        line(start, y + (answer || name.length() > 0 ? 8 : 0), end, y + 8, colour, 1.5, answer, answer ? DecorationShape.ARROW : DecorationShape.TRIANGLE);
        double left = Math.min(x[from], x[to]) + 7;
        align(text(name, left, y - 9, Math.min(171, Math.abs(x[to] - x[from]) - 14), 16, 13, INK), TextAlign.CENTER);
    }

    static void state(String name, double x, double y, Color fill) {
        XSLFAutoShape state = shape(ShapeType.ROUND_RECT, "**" + name + "**", x, y, 120, 50, 16, fill, INK, INK);
        ((CTShape) state.getXmlObject()).getSpPr().getPrstGeom().getAvLst().getGdArray(0).setFmla("val 40000");
    }

    static void transition(double x1, double y1, double x2, double y2, String name, double labelX, double labelY, double width) {
        arrow(x1, y1, x2, y2);
        align(text(name, labelX, labelY, width, 18, 13, SOFT), TextAlign.CENTER);
    }

    static void umlClass(String name, String fields, double x, double y, Color fill) {
        XSLFAutoShape head = shape(ShapeType.RECT, "**" + name + "**", x, y, 188, 32, 16, fill, INK, INK);
        inset(head, 4, 2);
        XSLFAutoShape body = align(shape(ShapeType.RECT, fields, x, y + 32, 188, 70, 15, WHITE, INK, INK), TextAlign.LEFT);
        inset(body, 10, 4);
    }

    static void across(double x1, double x2, double y, String start, String end) {
        line(x1, y, x2, y, INK, 1.25, false, null);
        text(start, x1 + 3, y - 15, 20, 14, 11, INK);
        align(text(end, x2 - 25, y - 15, 22, 14, 11, INK), TextAlign.RIGHT);
    }

    static void down(double x, double y1, double y2, String start, String end) {
        line(x, y1, x, y2, INK, 1.25, false, null);
        text(start, x + 5, y1 + 1, 14, 14, 11, INK);
        text(end, x + 5, y2 - 15, 14, 14, 11, INK);
    }

    static void pages() throws IOException {
        slide("L'employé signale, le responsable décide", "À gauche, l'employé choisit la machine, voit sa photo et coche ce qu'il a remarqué. À droite, le responsable approuve, refuse ou met en attente, avec une raison. Les données affichées sont des données de démonstration. (45 secondes)");
        picture("request_new.png", new int[] {540, 120, 1780, 1830}, "Page de création d'une demande", 44, 124, 420, 366);
        picture("request_review.png", new int[] {540, 120, 2340, 1420}, "Page de traitement d'une demande", 420, 124, 496, 366);
        caption("**Employé** : nouvelle demande", 44, 96, 350);
        caption("**Responsable** : approuver ou refuser", 420, 96, 450);
        text("La photo de la machine évite de se tromper, et les signes cochés servent déjà au diagnostic.", 420, 446, 496, 50, 17, INK);

        slide("Le planning montre qui est disponible", "Le calendrier montre les interventions par mois ou par semaine. La charge compare les heures prévues à une semaine de 40 heures et propose un technicien selon sa spécialité et sa disponibilité. (45 secondes)");
        picture("planning.png", new int[] {540, 120, 2340, 1880}, "Calendrier des interventions", 44, 124, 424, 340);
        picture("workload.png", new int[] {540, 120, 2340, 1060}, "Charge de travail des techniciens", 492, 124, 424, 340);
        caption("**Calendrier** du mois", 44, 96, 400);
        caption("**Charge** de chaque technicien", 492, 96, 400);
        text("- Heures prévues par rapport à une semaine de 40 h\n- Un clic ouvre les travaux du technicien\n- Aide au choix : « Qui doit le faire ? »", 492, 334, 424, 120, 18, INK);

        slide("La page de travail du technicien", "C'est la page la plus importante. Le technicien reconnaît la machine, lit sa plaque et sait où il en est. Cette page marche aussi sur téléphone. (30 secondes)");
        double[] hero = picture("work.png", new int[] {556, 256, 2262, 1052}, "Page d'une intervention sur un compresseur", 44, 96, 872, 356);
        text("**Machine, lieu, état et étapes :** tout est visible avant de commencer.", 44, 96 + hero[1] + 14, 872, 26, 18, INK);

        slide("L'assistant répond comme un collègue", "Lire la conversation : il reconnaît le sifflement, donne la cause la plus probable, puis les étapes. Il prévient aussi qu'une réparation n'a pas tenu sur cette machine. Il comprend l'anglais, le français et quelques mots tunisiens. Ce n'est pas un ChatGPT : il utilise seulement notre historique. (1 min 30, ou démonstration en direct)");
        picture("work.png", new int[] {558, 1342, 1412, 1446}, "Conversation avec l'assistant de réparation", 44, 100, 400, 400);
        picture("phone.png", new int[] {0, 0, 1170, 2532}, "L'assistant sur un téléphone", 468, 100, 190, 400);
        text("- Il comprend ce que le technicien écrit\n- Il pose **une question à la fois**\n- Il donne les **étapes** de la réparation\n- Il **prévient** si une réparation n'a pas tenu sur cette machine\n- Il dit quand il **ne sait pas**", 690, 100, 226, 290, 18, INK);
        text("Fonctionne localement, sur l'historique des réparations", 690, 440, 226, 46, 15, DEEP);

        slide("Expliquer la réparation est obligatoire", "Tant que ce formulaire n'est pas rempli, le travail reste ouvert. L'explication devient une solution en brouillon ; un responsable ou un expert la publie ensuite. Les photos montrent l'avant, le pendant et l'après. (45 secondes)");
        picture("work.png", new int[] {558, 4740, 1412, 1276}, "Formulaire : comment avez-vous réparé la machine ?", 44, 100, 440, 400);
        String[][] steps = {{"1", "Le technicien explique", "La cause, les étapes, le résultat et le contrôle"}, {"2", "Le système enregistre", "Une solution en brouillon, liée à la machine"},
                {"3", "Un expert publie", "La solution est proposée aux autres techniciens"}};
        for (int i = 0; i < 3; i++) {
            double y = 108 + i * 124;
            inset(shape(ShapeType.ELLIPSE, "**" + steps[i][0] + "**", 520, y, 44, 44, 19, i == 0 ? SIGNAL : INK, null, i == 0 ? INK : WHITE), 0, 0);
            head(steps[i][1], 582, y + 4, 334, 30, 21, INK);
            text(steps[i][2], 582, y + 36, 334, 50, 18, SOFT);
        }

        slide("Une solution est publiée avec ses preuves", "Cette solution a 84 % de succès complet estimé, mais entre 56 et 99 % : sept réparations ne suffisent pas pour être sûr. Chaque résultat reste consultable en dessous. (1 minute)");
        picture("solution.png", new int[] {540, 190, 2340, 1420}, "Fiche d'une solution avec sa fiabilité", 44, 100, 590, 400);
        align(head("84 %", 660, 100, 256, 62, 50, DEEP), TextAlign.LEFT);
        text("de succès complet estimé", 660, 162, 256, 26, 18, INK);
        head("56 à 99 %", 660, 212, 256, 40, 28, INK);
        text("intervalle probable, car il n'y a que 7 réparations", 660, 250, 256, 50, 18, INK);
        text("- L'avis d'un expert ne compte jamais comme une réparation\n- Une panne qui revient pendant l'observation compte comme un échec", 660, 330, 256, 140, 17, INK);

        slide("Valider pour ne pas apprendre des erreurs", "À gauche, les pannes revenues à juger et les réparations que personne n'a confirmées. À droite, les pannes récurrentes et les savoir-faire tenus par une seule personne. (45 secondes)");
        picture("validation.png", new int[] {540, 120, 2340, 1780}, "Page de validation des résultats", 44, 124, 424, 330);
        picture("insights.png", new int[] {540, 120, 2340, 1780}, "Analyse des connaissances", 492, 124, 424, 330);
        caption("**Validation** : juger les retours de panne", 44, 96, 424);
        caption("**Analyse** : pannes récurrentes et savoirs fragiles", 492, 96, 424);
        text("Le silence n'est jamais un succès, et personne ne confirme seul sa propre réussite.", 44, 464, 872, 28, 18, INK);

        slide("Le parc de machines et le tableau de bord", "Le tableau de bord donne au responsable ce qui demande une action. Chaque machine a une image ; l'administrateur peut la remplacer par une vraie photo. Le bouton EN | FR, en haut, change la langue de toute l'application : pages, notifications, assistant et rapports. (45 secondes)");
        picture("dashboard.png", new int[] {504, 0, 2376, 1800}, "Tableau de bord du responsable", 44, 124, 424, 340);
        picture("equipment.png", new int[] {504, 0, 2376, 1800}, "Liste des machines avec leurs images", 492, 124, 424, 340);
        caption("**Tableau de bord** : en français ou en anglais", 44, 96, 424);
        caption("**Machines** : image, lieu et état", 492, 96, 424);

        slide("Des rapports qui disent quoi regarder", "La rubrique « À retenir » écrit des phrases à partir des chiffres. Le même rapport se télécharge en PDF, en Excel et en CSV. (30 secondes)");
        picture("reports.png", new int[] {504, 700, 2376, 1560}, "Page des rapports de maintenance", 44, 124, 470, 340);
        picture("report-pdf.png", null, "Première page du rapport PDF", 538, 124, 378, 300);
        caption("**Page Rapports** : constats et indicateurs", 44, 96, 470);
        caption("**Export PDF** prêt à imprimer", 538, 96, 378);
        text("Aussi disponible en **Excel** et en **CSV**, avec la façon dont chaque machine a été réparée.", 538, 408, 378, 60, 17, INK);
    }

    static void results() throws Exception {
        slide("Comment l'assistant trouve la cause", "Trois idées du module. D'abord les mots : on compare avec les anciennes pannes. Ensuite les signes vérifiés : un modèle bayésien classe les causes. Enfin la fiabilité de chaque réparation avec son incertitude : 3 succès sur 3 donnent 80 %, entre 40 et 99 %. (1 min 30)");
        String[][] ideas = {{"Les mots", "TF-IDF et cosinus", "La description est comparée aux anciennes pannes du même type de machine.", "Première idée"},
                {"Les signes", "Bayes naïf", "Chaque signe présent ou absent change le classement des causes.", "Cause probable"},
                {"Les preuves", "Loi de Dirichlet", "Plus il y a de réparations vérifiées, plus l'intervalle se resserre.", "Réparation fiable"}};
        for (int i = 0; i < 3; i++) {
            double x = 44 + i * 298;
            box("", x, 104, 276, 226, 16, i == 1 ? WARM : PALE, null, INK);
            head(ideas[i][0], x + 18, 118, 240, 32, 24, INK);
            text("**" + ideas[i][1] + "**", x + 18, 152, 240, 24, 17, DEEP);
            text(ideas[i][2], x + 18, 182, 240, 92, 18, INK);
            text("→ **" + ideas[i][3] + "**", x + 18, 290, 240, 26, 18, INK);
        }
        text("**Même 100 % de succès ne veut pas dire « sûr »**", 44, 350, 400, 26, 18, INK);
        interval("3 succès sur 3", 386, 80, 40, 99);
        interval("45 succès sur 50", 432, 88, 79, 96);
        text("Trait orange : valeur estimée\nBarre grise : intervalle à 95 %", 770, 388, 160, 44, 12, SOFT);

        slide("Le modèle trouve mieux la cause, avec une avance modeste", "Évaluation sur 200 usines fictives de test, 200 pannes chacune. À 10 cas résolus : 49,9 % contre 40,7 % avec la cause la plus fréquente. À 200 cas : 65,4 %. L'avance sur les facteurs de certitude est faible, entre 0,9 et 2,4 points. Ce sont des données simulées, et c'est le modèle par signes qui est évalué, pas la conversation. (1 minute)");
        chart();
        head("49,9 %", 672, 108, 244, 50, 40, DEEP);
        text("de premières suggestions correctes avec 10 cas résolus", 672, 158, 244, 50, 17, INK);
        head("65,4 %", 672, 228, 244, 50, 40, INK);
        text("avec 200 cas résolus", 672, 278, 244, 28, 17, INK);
        card("**Données simulées**\n200 usines fictives. Aucune usine réelle n'a encore été testée.", 672, 340, 244, 116, 17, WARM, INK);

        slide("Une application testée et protégée", "Les 55 tests d'intégration tournent sur une vraie base PostgreSQL, et certains essaient de tricher directement en SQL. (45 secondes)");
        String[][] numbers = {{"88", "tests unitaires réussis"}, {"55", "tests sur une vraie base PostgreSQL"}, {"32", "pages testées avec 5 comptes et en 2 langues, sans erreur"}};
        for (int i = 0; i < 3; i++) {
            box("", 44 + i * 298, 104, 276, 150, 16, i == 0 ? INK : PALE, null, INK);
            head(numbers[i][0], 62 + i * 298, 114, 240, 74, 56, i == 0 ? SIGNAL : INK);
            text(numbers[i][1], 62 + i * 298, 188, 240, 56, 18, i == 0 ? WHITE : INK);
        }
        head("Sécurité", 44, 286, 400, 30, 22, INK);
        text("- Mots de passe hachés avec BCrypt\n- Compte bloqué après plusieurs échecs de connexion\n- Jeton CSRF sur tous les formulaires\n- Droits vérifiés pour chaque page", 44, 318, 420, 150, 18, INK);
        head("Intégrité", 492, 286, 400, 30, 22, INK);
        text("- Une réparation et son explication : une seule transaction\n- Les preuves validées ne sont jamais modifiées\n- Deux personnes ne peuvent pas écraser le même travail", 492, 318, 424, 150, 18, INK);

        slide("Ce qui reste à faire", "Dire les limites avant que le jury ne les demande. La première suite est de tester avec de vraies réparations. (45 secondes)");
        box("", 44, 104, 424, 280, 16, WARM, null, INK);
        box("", 492, 104, 424, 280, 16, PALE, null, INK);
        head("Limites", 64, 118, 380, 32, 24, DEEP);
        text("- Toutes les données sont simulées\n- Avec peu de cas, le modèle est trop sûr de lui\n- L'assistant reconnaît des mots : une phrase inhabituelle peut lui échapper\n- Les noms et textes saisis restent dans leur langue", 64, 154, 384, 220, 20, INK);
        head("Prochaine étape : un essai avec de vraies réparations", 44, 416, 872, 40, 26, INK);
        head("Perspectives", 512, 118, 380, 32, 24, INK);
        text("- Tester avec l'historique d'une vraie entreprise\n- Ajouter l'arabe au français et à l'anglais\n- Relier les capteurs des machines pour prévenir les pannes\n- Ajouter un modèle de langage installé localement", 512, 154, 384, 220, 20, INK);

        slide("Une réparation expliquée profite à tous", "Conclure avec la phrase centrale, remercier le jury et passer aux questions.");
        for (XSLFShape shape : s.getShapes().toArray(new XSLFShape[0])) {
            if (shape != s.getPlaceholder(0)) {
                s.removeShape(shape);
            }
        }
        dark();
        XSLFTextShape title = s.getPlaceholder(0);
        place(title, 60, 64, 840, 60);
        title.clearText();
        write(title, "Une réparation expliquée profite à tous", 38, WHITE, true, TextAlign.LEFT, HEAD);
        String[][] messages = {{"Capitaliser", "Chaque réparation terminée laisse une explication réutilisable."}, {"Assister", "Le technicien reçoit une cause probable et des étapes claires."},
                {"Rester honnête", "L'application montre ses preuves et dit quand elle ne sait pas."}};
        for (int i = 0; i < 3; i++) {
            box("", 60 + i * 286, 166, 268, 170, 16, new Color(0x242A2F), null, WHITE);
            head(messages[i][0], 78 + i * 286, 184, 232, 32, 23, new Color(0xFF8A5C));
            text(messages[i][1], 78 + i * 286, 222, 232, 100, 19, WHITE);
        }
        head("Merci de votre attention", 60, 386, 500, 40, 28, WHITE);
        text("Vos questions sont les bienvenues.\nWael Riahi · iTeam University", 60, 430, 600, 60, 18, new Color(0xB9C2C9));
    }

    static void interval(String name, double y, double value, double low, double high) {
        double x = 200, w = 440;
        text(name, 44, y + 4, 150, 24, 17, INK);
        box("", x, y + 12, w, 8, 8, PALE, null, INK);
        box("", x + w * low / 100, y + 8, w * (high - low) / 100, 16, 8, new Color(0x8A97A0), null, INK);
        shape(ShapeType.RECT, "", x + w * value / 100 - 2.5, y + 2, 5, 28, 8, SIGNAL, null, INK);
        text("**" + (int) value + " %**", x + w + 14, y + 4, 60, 24, 17, INK);
    }

    static void chart() throws Exception {
        List<String[]> rows = new ArrayList<>();
        for (String line : Files.readAllLines(new File("docs/evaluation/causes_test.csv").toPath())) {
            rows.add(line.split(",", -1));
        }
        String[] methods = {"frequency", "similar_cases", "certainty_factors", "bayes"};
        String[] names = {"Cause la plus fréquente", "5 cas similaires", "Facteurs de certitude", "Modèle retenu (Bayes)"};
        int[] colours = {0xB3BCC2, 0x6B7780, 0x14181B, 0xFF5A1F};
        String[] sizes = {"3", "5", "10", "20", "30", "50", "100", "200"};
        XSLFChart chart = SHOW.createChart();
        s.addChart(chart, new Rectangle2D.Double(Units.toEMU(44), Units.toEMU(100), Units.toEMU(604), Units.toEMU(392)));
        var across = chart.createCategoryAxis(AxisPosition.BOTTOM);
        across.setTitle("Nombre de cas résolus");
        var up = chart.createValueAxis(AxisPosition.LEFT);
        up.setTitle("Première suggestion correcte (%)");
        up.setCrosses(AxisCrosses.MIN);
        up.setMinimum(30);
        up.setMaximum(70);
        up.setMajorUnit(10);
        up.getOrAddMajorGridProperties().setLineProperties(new XDDFLineProperties(new XDDFSolidFillProperties(XDDFColor.from(new byte[] {(byte) 0xDD, (byte) 0xE1, (byte) 0xE4}))));
        var data = (XDDFLineChartData) chart.createData(ChartTypes.LINE, across, up);
        data.setVaryColors(false);
        for (int m = 0; m < methods.length; m++) {
            Double[] values = new Double[sizes.length];
            for (String[] row : rows) {
                for (int i = 0; i < sizes.length; i++) {
                    if (row[1].equals(methods[m]) && row[0].equals(sizes[i])) {
                        values[i] = Math.round(Double.parseDouble(row[2]) * 1000) / 10.0;
                    }
                }
            }
            var series = (XDDFLineChartData.Series) data.addSeries(
                    XDDFDataSourcesFactory.fromArray(sizes, chart.formatRange(new org.apache.poi.ss.util.CellRangeAddress(1, sizes.length, 0, 0)), 0),
                    XDDFDataSourcesFactory.fromArray(values, chart.formatRange(new org.apache.poi.ss.util.CellRangeAddress(1, sizes.length, m + 1, m + 1)), m + 1));
            series.setTitle(names[m], chart.setSheetTitle(names[m], m + 1));
            series.setSmooth(false);
            series.setMarkerStyle(MarkerStyle.CIRCLE);
            var fill = new XDDFSolidFillProperties(XDDFColor.from(new byte[] {(byte) (colours[m] >> 16), (byte) (colours[m] >> 8), (byte) colours[m]}));
            var line = new XDDFLineProperties(fill);
            line.setWidth(m == 3 ? 3.5 : 2.0);
            series.setLineProperties(line);
            var ct = chart.getCTChart().getPlotArea().getLineChartArray(0).getSerArray(m).getMarker();
            var properties = ct.isSetSpPr() ? ct.getSpPr() : ct.addNewSpPr();
            byte[] rgb = {(byte) (colours[m] >> 16), (byte) (colours[m] >> 8), (byte) colours[m]};
            properties.addNewSolidFill().addNewSrgbClr().setVal(rgb);
            properties.addNewLn().addNewSolidFill().addNewSrgbClr().setVal(rgb);
        }
        chart.plot(data);
        chart.getOrAddLegend().setPosition(LegendPosition.BOTTOM);
        var body = chart.getCTChartSpace().isSetTxPr() ? chart.getCTChartSpace().getTxPr() : chart.getCTChartSpace().addNewTxPr();
        body.addNewBodyPr();
        var defaults = body.addNewP().addNewPPr().addNewDefRPr();
        defaults.setSz(1400);
        defaults.addNewSolidFill().addNewSrgbClr().setVal(new byte[] {0x14, 0x18, 0x1B});
    }
}
