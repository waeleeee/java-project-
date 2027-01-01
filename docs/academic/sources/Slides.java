import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import javax.imageio.ImageIO;
import org.apache.poi.sl.usermodel.PictureData.PictureType;
import org.apache.poi.sl.usermodel.Placeholder;
import org.apache.poi.sl.usermodel.ShapeType;
import org.apache.poi.sl.usermodel.TableCell.BorderEdge;
import org.apache.poi.sl.usermodel.TextParagraph.TextAlign;
import org.apache.poi.sl.usermodel.VerticalAlignment;
import org.apache.poi.util.Units;
import org.apache.poi.xslf.usermodel.SlideLayout;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFAutoShape;
import org.apache.poi.xslf.usermodel.XSLFPictureShape;
import org.apache.poi.xslf.usermodel.XSLFShape;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTable;
import org.apache.poi.xslf.usermodel.XSLFTableCell;
import org.apache.poi.xslf.usermodel.XSLFTableRow;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextRun;
import org.apache.poi.xslf.usermodel.XSLFTextShape;

/**
 * Builds the French slides. Run with -Dfile.encoding=UTF-8 and the libraries of target/maintenix/WEB-INF/lib.
 * Arguments: figures folder, screenshots folder, output.pptx, preview folder.
 */
public class Slides {
    static final Color MAIN = new Color(0x067D68), INK = new Color(0x14252B), SOFT = new Color(0x52636A);
    static final Color PALE = new Color(0xE6F4F0), ORANGE = new Color(0xB85F14), ORANGE_PALE = new Color(0xFBEEE3);
    static final XMLSlideShow SHOW = new XMLSlideShow();
    static String figures, shots;
    static final double[] WHOLE = {0, 0, 1, 1};
    static int count;

    /** French typography: non-breaking spaces before double punctuation and inside quotation marks. */
    static String fr(String text) {
        return text.replaceAll(" ([:;?!%»])", "\u00a0$1").replace("« ", "«\u00a0").replace("'", "’");
    }

    static XSLFSlide slide(String title, String notes) {
        XSLFSlide slide = SHOW.createSlide(SHOW.getSlideMasters().get(0).getLayout(SlideLayout.TITLE_ONLY));
        XSLFTextShape box = slide.getPlaceholder(0);
        box.setAnchor(new Rectangle(44, 26, 872, 62));
        box.setVerticalAlignment(VerticalAlignment.MIDDLE);
        box.clearText();
        box.setLeftInset(0);
        write(box, title, 29, INK, true, TextAlign.LEFT);
        for (XSLFShape shape : slide.getShapes().toArray(new XSLFShape[0])) {
            if (shape != box) {
                slide.removeShape(shape);
            }
        }
        count++;
        text(slide, "MAINTENIX", 44, 508, 300, 22, 11, SOFT, false);
        XSLFAutoShape page = text(slide, String.valueOf(count), 816, 508, 100, 22, 11, SOFT, false);
        page.getTextParagraphs().get(0).setTextAlign(TextAlign.RIGHT);
        notes(slide, notes);
        return slide;
    }

    static void notes(XSLFSlide slide, String notes) {
        for (XSLFTextShape shape : SHOW.getNotesSlide(slide).getPlaceholders()) {
            if (shape.getTextType() == Placeholder.BODY) {
                shape.setText(fr(notes));
            }
        }
    }

    /** Writes lines separated by \n; **...** is bold; a line starting with "- " is a bullet. */
    static void write(XSLFTextShape box, String content, double size, Color colour, boolean bold, TextAlign align) {
        for (String line : fr(content).split("\n")) {
            XSLFTextParagraph p = box.addNewTextParagraph();
            p.setTextAlign(align);
            p.setLineSpacing(100.0);
            boolean bullet = line.startsWith("- ");
            p.setBullet(bullet);
            if (bullet) {
                p.setBulletCharacter("•");
                p.setLeftMargin(18.0);
                p.setIndent(-18.0);
                p.setSpaceBefore(-8.0);
                line = line.substring(2);
            }
            String[] parts = line.split("\\*\\*", -1);
            for (int i = 0; i < parts.length; i++) {
                if (!parts[i].isEmpty()) {
                    XSLFTextRun run = p.addNewTextRun();
                    run.setText(parts[i]);
                    run.setFontFamily("Calibri");
                    run.setFontSize(size);
                    run.setFontColor(colour);
                    run.setBold(bold || i % 2 == 1);
                    ((org.openxmlformats.schemas.drawingml.x2006.main.CTRegularTextRun) run.getXmlObject()).getRPr().setLang("fr-FR");
                }
            }
        }
    }

    static XSLFAutoShape text(XSLFSlide slide, String content, int x, int y, int w, int h, double size, Color colour, boolean bold) {
        XSLFAutoShape box = slide.createAutoShape();
        box.setShapeType(ShapeType.RECT);
        box.setAnchor(new Rectangle(x, y, w, h));
        box.setFillColor(null);
        box.setLineColor(null);
        box.setLeftInset(0);
        box.setRightInset(0);
        box.setTopInset(0);
        box.setBottomInset(0);
        box.setVerticalAlignment(VerticalAlignment.TOP);
        box.clearText();
        write(box, content, size, colour, bold, TextAlign.LEFT);
        return box;
    }

    static XSLFAutoShape card(XSLFSlide slide, String content, int x, int y, int w, int h, double size, Color fill, Color line, Color colour) {
        XSLFAutoShape box = text(slide, content, x, y, w, h, size, colour, false);
        box.setShapeType(ShapeType.ROUND_RECT);
        box.getXmlObject();
        box.setFillColor(fill);
        box.setLineColor(line);
        box.setLineWidth(1.25);
        box.setLeftInset(16);
        box.setRightInset(16);
        box.setTopInset(8);
        box.setBottomInset(8);
        box.setVerticalAlignment(VerticalAlignment.MIDDLE);
        setRadius(box);
        return box;
    }

    static void setRadius(XSLFAutoShape box) {
        var geometry = ((org.openxmlformats.schemas.presentationml.x2006.main.CTShape) box.getXmlObject()).getSpPr().getPrstGeom();
        var values = geometry.isSetAvLst() ? geometry.getAvLst() : geometry.addNewAvLst();
        var guide = values.sizeOfGdArray() > 0 ? values.getGdArray(0) : values.addNewGd();
        guide.setName("adj");
        guide.setFmla("val 7000");
    }

    /** Fits a picture inside a frame. The crop gives the kept part: left, top, right, bottom, from 0 to 1. */
    static void picture(XSLFSlide slide, String path, double[] crop, String description, int x, int y, int w, int h, boolean border)
            throws IOException {
        BufferedImage image = ImageIO.read(new File(path));
        int left = (int) (crop[0] * image.getWidth()), top = (int) (crop[1] * image.getHeight());
        image = image.getSubimage(left, top, (int) (crop[2] * image.getWidth()) - left, (int) (crop[3] * image.getHeight()) - top);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        BufferedImage plain = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        plain.createGraphics().drawImage(image, 0, 0, Color.WHITE, null);
        ImageIO.write(plain, "png", bytes);
        double scale = Math.min(w / (double) image.getWidth(), h / (double) image.getHeight());
        int width = (int) (image.getWidth() * scale), height = (int) (image.getHeight() * scale);
        XSLFPictureShape shape = slide.createPicture(SHOW.addPicture(bytes.toByteArray(), PictureType.PNG));
        shape.setAnchor(new Rectangle(x + (w - width) / 2, y + (h - height) / 2, width, height));
        ((org.openxmlformats.schemas.presentationml.x2006.main.CTPicture) shape.getXmlObject()).getNvPicPr().getCNvPr()
                .setDescr(fr(description));
        if (border) {
            shape.setLineColor(new Color(0xCFDAD8));
            shape.setLineWidth(1);
        }
    }

    static void table(XSLFSlide slide, String[][] content, int[] widths, int x, int y, int rowHeight, double size) {
        XSLFTable table = slide.createTable();
        table.setAnchor(new Rectangle(x, y, 872, rowHeight * content.length));
        for (int r = 0; r < content.length; r++) {
            XSLFTableRow row = table.addRow();
            row.setHeight(rowHeight);
            for (String value : content[r]) {
                XSLFTableCell cell = row.addCell();
                cell.clearText();
                write(cell, value, size, INK, r == 0, TextAlign.LEFT);
                var body = ((org.openxmlformats.schemas.drawingml.x2006.main.CTTableCell) cell.getXmlObject()).getTxBody();
                if (body.getBodyPr() == null) {
                    body.addNewBodyPr();
                }
                cell.setVerticalAlignment(VerticalAlignment.MIDDLE);
                cell.setFillColor(r == 0 ? PALE : Color.WHITE);
                cell.setBorderColor(BorderEdge.bottom, new Color(0xD5DEDD));
                cell.setBorderWidth(BorderEdge.bottom, 1);
            }
        }
        for (int c = 0; c < widths.length; c++) {
            table.setColumnWidth(c, widths[c]);
        }
    }

    public static void main(String[] args) throws IOException {
        figures = args[0] + "/";
        shots = args[1] + "/";
        SHOW.setPageSize(new java.awt.Dimension(960, 540));
        SHOW.getProperties().getCoreProperties().setTitle("MAINTENIX : gestion des connaissances incertaines");
        SHOW.getProperties().getCoreProperties().setCreator("");

        XSLFSlide s = slide("MAINTENIX", "Se présenter, puis annoncer le fil : le problème, les règles, les modèles, la démonstration, les résultats et les limites.");
        for (XSLFShape shape : s.getShapes().toArray(new XSLFShape[0])) {
            if (shape != s.getPlaceholder(0)) {
                s.removeShape(shape);
            }
        }
        // The slide needs its own background: getBackground() would return, and change, the one shared by every slide.
        var background = s.getXmlObject().getCSld().addNewBg().addNewBgPr();
        background.addNewSolidFill().addNewSrgbClr().setVal(new byte[] {0x0F, 0x2A, 0x2C});
        background.addNewEffectLst();
        XSLFTextShape title = s.getPlaceholder(0);
        title.clearText();
        // Same trap: setAnchor() on a placeholder without its own position moves the one of the layout.
        var position = ((org.openxmlformats.schemas.presentationml.x2006.main.CTShape) title.getXmlObject()).getSpPr().addNewXfrm();
        position.addNewOff().setX(Units.toEMU(77));
        position.getOff().setY(Units.toEMU(130));
        position.addNewExt().setCx(Units.toEMU(820));
        position.getExt().setCy(Units.toEMU(80));
        write(title, "MAINTENIX", 60, Color.WHITE, true, TextAlign.LEFT);
        text(s, "Gestion de la maintenance et des connaissances incertaines", 77, 218, 800, 40, 27, new Color(0x8DDBC8), false);
        text(s, "Module : Gestion de la connaissance incertaine", 77, 268, 800, 30, 18, new Color(0xC9D8D8), false);
        text(s, "[À COMPLÉTER : noms et prénoms]\n[À COMPLÉTER : encadrant(e), établissement, année universitaire]", 77, 400, 800, 60, 17, new Color(0xFFE08A), false);

        s = slide("Le logiciel sait qui a réparé, pas ce qui fonctionne", "Insister sur la phrase de droite : un pourcentage seul ne dit pas combien de preuves il y a derrière. C'est le sujet du module.");
        text(s, "Devant une panne, le technicien se pose deux questions :", 44, 112, 872, 30, 20, SOFT, false);
        card(s, "**Quelle est la cause probable ?**\nd'après les symptômes observés", 44, 156, 424, 110, 21, PALE, MAIN, INK);
        card(s, "**Quelle réparation fonctionne vraiment ?**\net peut-on y croire ?", 492, 156, 424, 110, 21, PALE, MAIN, INK);
        text(s, "« 100 % de réussite »", 44, 318, 424, 50, 34, ORANGE, true);
        text(s, "peut vouloir dire : une seule réparation,\nfaite hier, que personne n'a vérifiée.", 492, 314, 424, 70, 21, INK, false);
        text(s, "Notre objectif : réutiliser l'expérience des techniciens **en montrant ce qu'on ne sait pas encore**.", 44, 428, 872, 40, 20, INK, false);

        s = slide("Les faits, les preuves et les connaissances sont séparés", "Un score n'est jamais saisi ni stocké. Il est recalculé à partir des preuves à chaque lecture, donc il ne peut pas les contredire.");
        String[][] layers = {{"Faits", "Symptômes, causes, réparations, retours signalés", "Saisis par des personnes"},
                {"Preuves", "Décisions qui respectent les règles de validation", "Les seules comptées"},
                {"Connaissances", "Fiabilité des solutions, causes probables", "Calculées à chaque lecture"}};
        for (int i = 0; i < 3; i++) {
            int x = 44 + i * 306;
            card(s, "**" + layers[i][0] + "**\n" + layers[i][1], x, 138, 260, 170, 21, i == 0 ? Color.WHITE : i == 1 ? PALE : new Color(0xC9E6DE), MAIN, INK);
            text(s, layers[i][2], x, 322, 260, 30, 18, MAIN, true).getTextParagraphs().get(0).setTextAlign(TextAlign.CENTER);
            if (i < 2) {
                XSLFAutoShape arrow = text(s, "", x + 267, 210, 32, 26, 10, INK, false);
                arrow.setShapeType(ShapeType.RIGHT_ARROW);
                arrow.setFillColor(MAIN);
            }
        }
        text(s, "« Non vérifié » n'est jamais lu comme « absent ». Un avis d'expert n'est jamais compté comme une réparation.", 44, 410, 872, 60, 20, INK, false);

        s = slide("Terminé ne veut pas dire réussi", "Le succès complet exige une période d'observation et quelqu'un d'autre que le technicien. Après la période, un retour n'annule pas le succès : il alimente le taux de récidive.");
        picture(s, figures + "validation.png", WHOLE, "Parcours d'une réparation jusqu'à la preuve", 44, 96, 590, 400, false);
        text(s, "- La durée d'observation dépend du type de machine.\n- **Le silence n'est jamais un succès.**\n- Personne ne juge sa propre réparation.\n- Les preuves ne sont jamais modifiées, seulement remplacées par une nouvelle décision.", 660, 140, 256, 320, 19, INK, false);

        s = slide("La fiabilité est toujours donnée avec sa marge d'erreur", "Distribution de Dirichlet sur trois résultats. L'intervalle vient de la loi Bêta du succès complet. L'incertitude n'est pas un quatrième résultat. En logique subjective, la masse d'incertitude vaut 2 / (N + 2).");
        picture(s, figures + "intervalles_diapo.png", WHOLE, "Intervalles crédibles selon le nombre de preuves", 44, 100, 580, 390, false);
        text(s, "**Distribution de Dirichlet**\n(succès complet, partiel, échec)", 650, 120, 266, 60, 19, INK, false);
        card(s, "(succès + 2 × départ)\n÷ (réparations + 2)", 650, 190, 266, 80, 20, PALE, MAIN, INK);
        text(s, "- 3 succès : 80 % (40 à 99)\n- 45 sur 50 : 88 % (79 à 96)\n- L'avis des experts déplace seulement le départ, entre 20 et 80 %.", 650, 286, 266, 190, 19, INK, false);

        s = slide("Deux indices du même phénomène ne comptent qu'une fois", "Exemple avec des valeurs choisies : 10 cas, dont 4 avec la cause. Le rapport du sifflement est 3,33. Un modèle par cause, car une panne peut avoir plusieurs causes : les scores ne font pas 100 %.");
        text(s, "Bayes naïf, un modèle « oui / non » par cause. Exemple : « joint usé », 4 cas sur 10.", 44, 104, 872, 30, 19, SOFT, false);
        String[][] steps = {{"42 %", "au départ"}, {"70 %", "sifflement présent"}, {"89 %", "+ air senti à la main,\ncalcul naïf"}, {"70 %", "+ air senti à la main,\nvote partagé"}};
        for (int i = 0; i < 4; i++) {
            boolean naive = i == 2;
            XSLFAutoShape box = card(s, "**" + steps[i][0] + "**", 44 + i * 222, 156, 206, 90, 38, naive ? ORANGE_PALE : PALE, naive ? ORANGE : MAIN, naive ? ORANGE : MAIN);
            box.getTextParagraphs().get(0).setTextAlign(TextAlign.CENTER);
            XSLFAutoShape label = text(s, steps[i][1], 44 + i * 222, 254, 206, 50, 17, INK, false);
            label.getTextParagraphs().forEach(p -> p.setTextAlign(TextAlign.CENTER));
        }
        text(s, "- Le sifflement et l'air senti à la main viennent de la même fuite : ils partagent une voix.\n- Un symptôme non vérifié est ignoré.\n- Sous 10 cas résolus, pas de classement : seulement les cas similaires.\n- Le système propose le prochain contrôle le plus utile.", 44, 336, 872, 150, 20, INK, false);

        s = slide("Chaque question a son modèle", "Nous n'additionnons pas ces approches dans un score unique. Les facteurs de certitude servent de point de comparaison dans l'évaluation.");
        table(s, new String[][] {{"Approche", "Apport ou limite", "Notre choix"},
                {"Bayes naïf", "Apprend des cas et explique chaque symptôme", "**Causes possibles**"},
                {"Dirichlet et logique subjective", "Sépare le taux et la quantité de preuves", "**Fiabilité des solutions**"},
                {"Raisonnement à partir de cas", "Utile dès les premiers cas", "**Cas similaires**"},
                {"Facteurs de certitude", "Simples, mais combinaison peu fondée", "Comparaison"},
                {"Dempster-Shafer", "Suppose des sources indépendantes, délicat en cas de conflit", "Étudié, non retenu"},
                {"Logique floue", "Traite le graduel ; nos symptômes sont présents ou absents", "Non retenue"}},
                new int[] {250, 402, 220}, 44, 112, 52, 18);

        s = slide("L'application et la base appliquent les mêmes règles", "Le paquet knowledge ne connaît ni la base ni le web. C'est exactement ce code que l'évaluation exécute.");
        picture(s, figures + "architecture.png", WHOLE, "Architecture en couches", 44, 100, 560, 390, false);
        text(s, "- Java 17, Servlets, JSP, Hibernate, PostgreSQL ; sans Spring Boot.\n- 12 nouvelles tables, données existantes inchangées.\n- Les triggers refusent un succès sans confirmation indépendante.\n- **112 tests automatisés réussis**, dont des fraudes tentées en SQL direct.", 630, 130, 286, 340, 19, INK, false);

        s = slide("Démonstration : du symptôme à la cause", "Compte tech2, demande n° 5. Marquer les deux symptômes présents, enregistrer, lire le prochain contrôle, ouvrir Why? pour voir le poids de chaque symptôme. Données simulées.");
        picture(s, shots + "diagnosis.png", new double[] {0.21, 0.275, 1, 1}, "Écran de diagnostic", 44, 100, 560, 396, true);
        text(s, "1.  Marquer les symptômes : présent, absent ou non vérifié.\n\n2.  Lire les causes suggérées et ouvrir « Why? ».\n\n3.  Faire le contrôle proposé.\n\n4.  Choisir la solution la mieux étayée, puis enregistrer le résultat.", 632, 110, 284, 330, 20, INK, false);
        text(s, "Données simulées", 632, 462, 284, 26, 16, ORANGE, true);

        s = slide("Démonstration : une solution aux résultats contradictoires", "Calcul à refaire au tableau : (2 + 2 × 0,20) / 7 = 34 %. Ensuite, compte manager : trancher le retour signalé dans Validation et revenir voir la fiabilité.");
        picture(s, shots + "solution.png", new double[] {0.21, 0.155, 1, 0.635}, "Fiche de la solution « Tighten the outlet flange »", 44, 100, 540, 390, true);
        text(s, "« Resserrer la bride » : 2 succès, 3 échecs, un expert opposé.", 612, 120, 304, 80, 20, INK, false);
        card(s, "**34 %** de succès complet\nentre 7 et 70 %", 612, 212, 304, 86, 21, ORANGE_PALE, ORANGE, INK);
        text(s, "- Le système signale la contradiction au lieu de la moyenner en silence.\n- Chaque résultat reste consultable.", 612, 316, 304, 130, 19, INK, false);
        text(s, "Données simulées", 612, 462, 304, 26, 16, ORANGE, true);

        s = slide("Le modèle trouve mieux la cause, avec une avance modeste", "200 usines fictives de test par taille, 200 pannes chacune. Gain sur les facteurs de certitude : 2,0 points à 10 cas (erreur type 0,35), 1,2 point à 200 cas (erreur type 0,16). Nos facteurs de certitude sont appris sur les mêmes cas.");
        picture(s, figures + "classement_diapo.png", WHOLE, "Part des pannes dont la première suggestion est une vraie cause", 44, 96, 620, 396, false);
        text(s, "À 10 cas résolus :\n- **49,9 %** de premières suggestions correctes\n- 40,7 % avec la cause la plus fréquente\n- une vraie cause dans les trois premières : 83 %", 686, 130, 230, 250, 19, INK, false);
        text(s, "Simulation uniquement, aucune usine réelle", 686, 440, 230, 50, 16, ORANGE, true);

        s = slide("Avec peu de cas, le modèle est trop sûr de lui", "À 10 cas : quand il annonce environ 94 %, il a raison dans 75 % des cas. À 50 cas : 90 %. À 200 cas : 94 %. Le vote partagé n'améliore pas le classement mais réduit l'erreur de calibration.");
        picture(s, figures + "calibration.png", WHOLE, "Probabilité affichée et fréquence observée", 44, 100, 872, 290, false);
        text(s, "À 10 cas, « 94 % » signifie en réalité **75 %**. L'écran affiche donc des mots plutôt qu'un pourcentage, et prévient que le classement n'est qu'un indice sous 50 cas.", 44, 410, 872, 70, 20, INK, false);

        s = slide("Ce que nous ne pouvons pas encore affirmer", "Si on demande pourquoi 10 cas : plus petite taille testée où le score de Brier bat les fréquences sur les usines de réglage, de très peu. C'est un minimum expérimental. Groupées par machine, les réparations donnent une couverture de 86 à 89 % au lieu de 95 %.");
        text(s, "Limites", 44, 108, 420, 30, 22, ORANGE, true);
        text(s, "- Toutes les données sont simulées.\n- Dix réparations sur une machine ne valent pas dix machines : l'intervalle est alors trop étroit.\n- Deux solutions combinées partagent le même résultat.\n- Les gens répondent surtout quand la panne revient.\n- Le seuil de 10 cas est expérimental.", 44, 142, 410, 340, 20, INK, false);
        text(s, "Suite possible", 506, 108, 410, 30, 22, MAIN, true);
        text(s, "- Valider sur un historique réel.\n- Corriger la confiance excessive à petit effectif.\n- Tenir compte des différences entre machines.\n- Proposer des actions préventives à partir des pannes récurrentes.", 506, 142, 410, 340, 20, INK, false);

        s = slide("Savoir dire « je ne sais pas encore » fait partie du résultat", "Conclure, remercier, puis passer aux questions.");
        String[] messages = {"**Des preuves validées**\nUne réparation ne compte comme succès complet qu'après observation et confirmation indépendante.",
                "**Une incertitude visible**\nChaque estimation montre le nombre de réparations, de machines et l'intervalle.",
                "**Une évaluation honnête**\nUn gain régulier mais modeste, mesuré en simulation ; la validation sur le terrain reste à faire."};
        for (int i = 0; i < 3; i++) {
            card(s, messages[i], 44, 112 + i * 106, 872, 92, 20, PALE, MAIN, INK);
        }
        text(s, "Merci. Avez-vous des questions ?", 44, 446, 872, 40, 24, MAIN, true);

        try (FileOutputStream out = new FileOutputStream(args[2])) {
            SHOW.write(out);
        }
        new File(args[3]).mkdirs();
        int index = 1;
        for (XSLFSlide slide : SHOW.getSlides()) {
            BufferedImage image = new BufferedImage(960, 540, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 960, 540);
            slide.draw(g);
            ImageIO.write(image, "png", new File(args[3], String.format("slide%02d.png", index++)));
        }
        System.out.println(SHOW.getSlides().size() + " slides, " + Files.size(new File(args[2]).toPath()) / 1024 + " KB");
    }
}
