"""Builds the French report. Usage: python rapport.py <figures folder> <screenshots folder> <output.docx>"""
import re
import sys
from pathlib import Path

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_COLOR_INDEX
from docx.oxml import OxmlElement, parse_xml
from docx.oxml.ns import nsdecls, qn
from docx.shared import Cm, Pt, RGBColor
from PIL import Image

FIG, SHOTS, OUT = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
MAIN, INK, SOFT = RGBColor(0x06, 0x7D, 0x68), RGBColor(0x14, 0x25, 0x2B), RGBColor(0x5B, 0x6B, 0x70)
NB = "\u00a0"
doc = Document()


def fr(text):
    """French typography: non-breaking spaces before double punctuation and inside quotation marks."""
    text = re.sub(r" ([:;?!%»])", NB + r"\1", text)
    return text.replace("« ", "«" + NB).replace("'", "’")


def setup():
    section = doc.sections[0]
    section.page_width, section.page_height = Cm(21), Cm(29.7)
    section.left_margin = section.right_margin = Cm(2.5)
    section.top_margin = section.bottom_margin = Cm(2.3)
    styles = doc.styles
    for name, size, before, after, colour in (("Normal", 11, 0, 7, INK), ("Heading 1", 20, 0, 12, MAIN),
                                              ("Heading 2", 14, 16, 6, INK), ("Heading 3", 12, 12, 4, MAIN),
                                              ("List Bullet", 11, 0, 4, INK), ("List Number", 11, 0, 4, INK),
                                              ("Caption", 9.5, 2, 12, SOFT)):
        style = styles[name]
        style.font.name, style.font.size, style.font.color.rgb = "Calibri", Pt(size), colour
        fonts = style.element.get_or_add_rPr().get_or_add_rFonts()
        for attribute in ("w:asciiTheme", "w:hAnsiTheme", "w:eastAsiaTheme", "w:cstheme"):
            fonts.attrib.pop(qn(attribute), None)
        for attribute in ("w:ascii", "w:hAnsi", "w:cs", "w:eastAsia"):
            fonts.set(qn(attribute), "Calibri")
        style.paragraph_format.space_before, style.paragraph_format.space_after = Pt(before), Pt(after)
        style.paragraph_format.line_spacing = 1.12 if name != "Caption" else 1
        if name.startswith("Heading"):
            style.font.bold = True
            style.paragraph_format.keep_with_next = True
    styles["Heading 1"].paragraph_format.page_break_before = True
    styles["Caption"].font.bold, styles["Caption"].font.italic = False, True
    language = OxmlElement("w:lang")
    language.set(qn("w:val"), "fr-FR")
    styles["Normal"].element.get_or_add_rPr().append(language)
    doc.core_properties.title = "MAINTENIX : gestion de la maintenance et des connaissances incertaines"
    doc.core_properties.language, doc.core_properties.author = "fr-FR", ""
    doc.core_properties.comments = ""


def runs(p, text):
    """**bold**, *italic* and [[blank to fill in]]."""
    for part in re.split(r"(\*\*.+?\*\*|\*.+?\*|\[\[.+?\]\])", fr(text)):
        if part.startswith("**"):
            p.add_run(part[2:-2]).bold = True
        elif part.startswith("[["):
            p.add_run("[" + part[2:-2] + "]").font.highlight_color = WD_COLOR_INDEX.YELLOW
        elif part.startswith("*") and len(part) > 2:
            p.add_run(part[1:-1]).italic = True
        elif part:
            p.add_run(part)
    return p


def number(headings):
    """Adds 1, 1.1, 1.2... except before the summary, the references and the appendix."""
    chapter = section = 0
    numbered = []
    for level, text in headings:
        if level == 1:
            plain = text in ("Résumé", "Références") or text.startswith("Annexe")
            chapter, section = chapter + (not plain), 0
            numbered.append((1, text if plain else f"{chapter}. {text}"))
        else:
            section += 1
            numbered.append((2, text if plain else f"{chapter}.{section} {text}"))
    return numbered


def h1(_): doc.add_heading(fr(next(titles)), 1)
def h2(_): doc.add_heading(fr(next(titles)), 2)
def h3(text): doc.add_heading(fr(text), 3)
def para(text): return runs(doc.add_paragraph(), text)


def bullets(*items):
    for item in items:
        runs(doc.add_paragraph(style="List Bullet"), item)


def field(p, code, shown):
    for kind, value in (("begin", None), (None, code), ("separate", None), ("text", shown), ("end", None)):
        r = p.add_run(shown if kind == "text" else "")
        if kind in ("begin", "separate", "end"):
            mark = OxmlElement("w:fldChar")
            mark.set(qn("w:fldCharType"), kind)
            r._r.append(mark)
        elif kind is None:
            instruction = OxmlElement("w:instrText")
            instruction.set(qn("xml:space"), "preserve")
            instruction.text = f" {value} "
            r._r.append(instruction)


numbers = {"Figure": 0, "Tableau": 0}
references = {}


def caption(kind, key, text, keep=False):
    numbers[kind] += 1
    references[key] = numbers[kind]
    p = doc.add_paragraph(style="Caption")
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER if kind == "Figure" else WD_ALIGN_PARAGRAPH.LEFT
    p.paragraph_format.keep_with_next = keep
    p.add_run(kind + NB)
    field(p, f"SEQ {kind} \\* ARABIC", str(numbers[kind]))
    runs(p, " : " + text)


def figure(path, key, text, width=15.5, crop=None):
    if crop:
        image = Image.open(path).convert("RGB")
        w, h = image.size
        path = FIG / f"_{key}.png"
        image.crop((int(crop[0] * w), int(crop[1] * h), int(crop[2] * w), int(crop[3] * h))).save(path)
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.keep_with_next = True
    p.paragraph_format.space_before = Pt(6)
    shape = p.add_run().add_picture(str(path), width=Cm(width))
    shape._inline.docPr.set("descr", text)
    caption("Figure", key, text)


def shade(cell, colour):
    cell._tc.get_or_add_tcPr().append(parse_xml(f'<w:shd {nsdecls("w")} w:val="clear" w:color="auto" w:fill="{colour}"/>'))


def table(key, text, header, body, widths, highlight=None):
    caption("Tableau", key, text, keep=True)
    t = doc.add_table(rows=1, cols=len(header))
    t.alignment, t.autofit = WD_TABLE_ALIGNMENT.CENTER, False
    t._tbl.tblPr.find(qn("w:tblLayout")).addprevious(parse_xml(
        f'<w:tblBorders {nsdecls("w")}>' + "".join(f'<w:{side} w:val="single" w:sz="4" w:space="0" w:color="D5DEDD"/>'
                                                   for side in ("top", "bottom", "insideH")) + "</w:tblBorders>"))
    for i, (cell, label) in enumerate(zip(t.rows[0].cells, header)):
        fill(cell, f"**{label}**", widths[i])
        shade(cell, "E6F4F0")
    t.rows[0]._tr.get_or_add_trPr().append(OxmlElement("w:tblHeader"))
    for n, line in enumerate(body):
        row = t.add_row()
        row._tr.get_or_add_trPr().append(OxmlElement("w:cantSplit"))
        for i, value in enumerate(line):
            fill(row.cells[i], value, widths[i], n < len(body) - 1)
            if highlight == i:
                shade(row.cells[i], "F3F9F7")
    doc.add_paragraph().paragraph_format.space_after = Pt(4)


def fill(cell, text, width, keep=True):
    cell.width = Cm(width)
    p = cell.paragraphs[0]
    p.paragraph_format.space_after = p.paragraph_format.space_before = Pt(3)
    p.paragraph_format.line_spacing = 1
    p.paragraph_format.keep_with_next = keep
    for run in runs(p, text).runs:
        run.font.size = Pt(9.5)


def equation(*parts):
    """Word equation; a tuple (a, b) is a fraction."""
    def text(value):
        value = value.replace("&", "&amp;").replace("<", "&lt;")
        return f'<m:r><w:rPr><w:rFonts w:ascii="Cambria Math" w:hAnsi="Cambria Math"/></w:rPr><m:t xml:space="preserve">{value}</m:t></m:r>'
    content = "".join(f"<m:f><m:num>{text(x[0])}</m:num><m:den>{text(x[1])}</m:den></m:f>" if isinstance(x, tuple) else text(x)
                      for x in parts)
    p = doc.add_paragraph()
    p._p.append(parse_xml(f'<m:oMathPara {nsdecls("w")} xmlns:m="http://schemas.openxmlformats.org/officeDocument/2006/math">'
                          f"<m:oMath>{content}</m:oMath></m:oMathPara>"))


def note(text):
    p = para(text)
    p.paragraph_format.left_indent = p.paragraph_format.right_indent = Cm(0.4)
    p.paragraph_format.space_before, p.paragraph_format.space_after = Pt(6), Pt(12)
    properties = p._p.get_or_add_pPr()
    shading = parse_xml(f'<w:shd {nsdecls("w")} w:val="clear" w:color="auto" w:fill="EEF7F4"/>')
    border = parse_xml(f'<w:pBdr {nsdecls("w")}><w:left w:val="single" w:sz="24" w:space="8" w:color="067D68"/></w:pBdr>')
    anchor = properties.find(qn("w:spacing"))
    anchor.addprevious(border)
    anchor.addprevious(shading)


def cover():
    def line(text, size, bold=False, colour=INK, before=0):
        p = runs(doc.add_paragraph(), text)
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_before = Pt(before)
        for run in p.runs:
            run.font.size, run.font.color.rgb = Pt(size), colour
            run.bold = bold or run.bold
    line("[[À COMPLÉTER : université / établissement]]", 13)
    line("[[À COMPLÉTER : département, filière et niveau]]", 12)
    line("Module : Gestion de la connaissance incertaine", 12, colour=SOFT, before=6)
    line("RAPPORT DE PROJET", 13, True, SOFT, 95)
    line("MAINTENIX", 40, True, MAIN, 8)
    line("Gestion de la maintenance et des connaissances incertaines", 18, True, INK)
    line("Une application web qui apprend des réparations validées et indique ce qu'elle ne sait pas encore", 12, colour=SOFT)
    line("Réalisé par : [[À COMPLÉTER : noms et prénoms]]", 12, before=95)
    line("Encadré par : [[À COMPLÉTER : nom de l'encadrant(e)]]", 12)
    line("Année universitaire : [[À COMPLÉTER]]", 12)


def contents(headings):
    p = doc.add_paragraph()
    p.paragraph_format.page_break_before = True
    run = p.add_run("Table des matières")
    run.bold, run.font.size, run.font.color.rgb = True, Pt(20), MAIN
    for i, (level, text) in enumerate(headings):
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(0.7 * (level - 1))
        p.paragraph_format.space_after = Pt(2)
        if i == 0:
            for kind, code in (("begin", None), (None, ' TOC \\o "1-2" \\h \\z \\u '), ("separate", None)):
                r = p.add_run()
                if kind:
                    mark = OxmlElement("w:fldChar")
                    mark.set(qn("w:fldCharType"), kind)
                    r._r.append(mark)
                else:
                    instruction = OxmlElement("w:instrText")
                    instruction.set(qn("xml:space"), "preserve")
                    instruction.text = code
                    r._r.append(instruction)
        p.add_run(text).bold = level == 1
        if i == len(headings) - 1:
            mark = OxmlElement("w:fldChar")
            mark.set(qn("w:fldCharType"), "end")
            p.add_run()._r.append(mark)
    update = OxmlElement("w:updateFields")
    update.set(qn("w:val"), "true")
    doc.settings.element.find(qn("w:compat")).addprevious(update)


def footer():
    section = doc.sections[0]
    section.different_first_page_header_footer = True
    p = section.footer.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.add_run("MAINTENIX — page ")
    field(p, "PAGE", "2")
    for run in p.runs:
        run.font.size, run.font.color.rgb = Pt(9), SOFT


def body():
    h1("Résumé")
    para("MAINTENIX est une application web de gestion de la maintenance. Un employé signale une panne, un responsable la planifie, un technicien la répare. Ce projet lui ajoute une mémoire : les symptômes observés, les causes confirmées et les résultats des réparations aident à traiter la panne suivante.")
    para("Or cette connaissance est incertaine. Une réparation terminée n'est pas forcément une réparation réussie ; un symptôme non vérifié n'est pas un symptôme absent ; cinq succès ne valent pas cinquante succès. Notre contribution est de représenter ces différences au lieu de les cacher.")
    para("Le module combine trois approches : le raisonnement à partir de cas, qui retrouve les pannes semblables ; un classifieur bayésien, qui classe les causes possibles ; et une distribution de Dirichlet, qui estime la fiabilité de chaque solution avec un intervalle crédible à 95 %. Une réparation ne compte comme succès complet qu'après une période d'observation et une confirmation indépendante du technicien. Ces règles sont garanties par l'application et par la base de données.")
    para("Sur des données **simulées**, le modèle place une vraie cause en tête dans 49,9 % des cas après 10 pannes résolues et dans 65,4 % après 200, contre 40,7 % et 44,8 % pour la simple cause la plus fréquente. Avec peu de données, il reste trop sûr de lui : l'interface le signale. Aucune usine réelle n'a été étudiée ; cette validation reste à faire.")
    para("**Mots-clés :** gestion des connaissances, incertitude, réseau bayésien naïf, distribution de Dirichlet, logique subjective, raisonnement à partir de cas, maintenance.")

    h1("Introduction")
    h2("Contexte et problème")
    para("Dans un atelier, le savoir de dépannage se trouve surtout dans la tête des techniciens. Quand l'un d'eux part, ce savoir part avec lui. Un logiciel de maintenance classique enregistre qui a fait quoi et quand, mais il ne répond pas à deux questions simples :")
    bullets("**Quelle est la cause probable** de cette panne, d'après les symptômes observés ?", "**Quelle réparation fonctionne vraiment**, et à quel point peut-on le croire ?")
    para("Répondre par un simple pourcentage serait trompeur. « 100 % de réussite » peut signifier une seule réparation, faite hier, que personne n'a vérifiée.")
    h2("Objectifs")
    bullets("Conserver une gestion de la maintenance complète : demandes, interventions, planification, maintenance préventive et rapports.",
            "Capturer les connaissances pendant le travail normal, sans double saisie.",
            "Séparer ce qui est observé, ce qui est validé et ce qui est calculé.",
            "Suggérer des causes et des solutions en affichant toujours la quantité de preuves.",
            "Évaluer honnêtement les modèles, y compris là où ils échouent.")
    h2("Démarche")
    para("Nous avons d'abord stabilisé l'application existante et corrigé ses défauts. Nous avons ensuite conçu les règles de validation **avant** les calculs, car un modèle exact nourri de fausses preuves donne de faux résultats. Enfin, nous avons développé, testé puis évalué le module.")

    h1("Présentation de MAINTENIX")
    h2("Acteurs")
    table("roles", "rôles et droits principaux", ["Rôle", "Maintenance", "Connaissances"],
          [["Employé", "Crée et suit ses demandes", "Signale des symptômes, confirme que la réparation tient ou signale un retour"],
           ["Technicien", "Réalise ses interventions", "Enregistre symptômes, causes et réparations ; propose des solutions"],
           ["Expert désigné", "Comme le technicien", "Pour ses types de machines : donne un avis, publie, tranche les retours signalés"],
           ["Responsable", "Valide, affecte, planifie, consulte les rapports", "Publie, tranche les retours, consulte les analyses, gère les listes"],
           ["Administrateur", "Gère aussi les utilisateurs et les équipements", "Désigne les experts et règle le modèle"]], [3, 5.6, 7.4])
    para("L'expert n'est pas un rôle supplémentaire : c'est une qualification donnée à un technicien pour un type de machine. Personne ne peut juger sa propre réparation ni donner un avis sur sa propre solution.")
    h2("Cycle d'une demande")
    para("Une demande passe par les états *nouvelle*, *en attente*, *approuvée*, *affectée*, *en cours* et *terminée* ; elle peut aussi être rejetée ou annulée. Chaque changement est contrôlé par le serveur, historisé et notifié aux personnes concernées.")
    h2("Fonctions de gestion")
    bullets("**Planification :** calendrier, charge des techniciens, conflits d'horaires et indisponibilités.",
            "**Délais (SLA) :** échéance selon la priorité et alertes de dépassement.",
            "**Maintenance préventive :** plans périodiques qui créent automatiquement les demandes et leurs listes de contrôle.",
            "**Rapports :** indicateurs filtrables, exportés en CSV, PDF et XLSX.",
            "**Tableau de bord :** liste « à traiter » adaptée à chaque rôle.")
    figure(SHOTS / "dashboard.png", "dashboard", "tableau de bord d'un responsable (données simulées)", 14.5)
    h2("Corrections apportées à l'existant")
    para("L'analyse de l'application a révélé quatre défauts, corrigés et couverts par des tests :")
    bullets("un technicien ne pouvait pas ouvrir les demandes qu'il avait lui-même signalées ;",
            "certaines notifications de replanification menaient à une page interdite au destinataire ;",
            "démarrer une intervention effaçait l'état « hors service » fixé manuellement ;",
            "les demandes approuvées étaient triées par ordre alphabétique des priorités et non par urgence.")
    para("Nous avons aussi ajouté le motif obligatoire d'un rejet ou d'une mise en attente, et le changement de mot de passe par l'utilisateur.")

    h1("Choisir une représentation de l'incertitude")
    h2("Quatre sources d'incertitude")
    table("sources", "sources d'incertitude et réponse du système", ["Source", "Exemple", "Réponse"],
          [["Information manquante", "Le symptôme n'a pas été vérifié", "Trois valeurs : présent, absent, non vérifié"],
           ["Hasard", "La même réparation réussit ici et échoue là", "Une probabilité et non un oui ou non"],
           ["Manque de preuves", "Une seule réparation connue", "Un intervalle crédible, large au début"],
           ["Désaccord", "Succès et échecs, avis opposés", "Un signal « résultats contradictoires » ; avis séparés des résultats"]], [3.7, 5.6, 6.7])
    h2("Comparaison des approches")
    table("theories", "approches étudiées", ["Approche", "Force", "Limite pour notre cas", "Décision"],
          [["Facteurs de certitude [1]", "Simples, proches du raisonnement d'un expert", "Combinaison peu fondée ; pas de notion de quantité de preuves", "Méthode de comparaison"],
           ["Théorie de Dempster-Shafer [2]", "Représente l'ignorance explicitement", "La règle de combinaison suppose des sources indépendantes ; elle est délicate en cas de fort conflit", "Étudiée, non retenue"],
           ["Logique floue [3]", "Traite les notions graduelles (« un peu chaud »)", "Nos symptômes sont présents ou absents : notre problème est le doute, pas le flou", "Non retenue"],
           ["Bayes naïf [4, 5]", "Apprend des cas, s'explique symptôme par symptôme", "Suppose les symptômes indépendants", "Retenu pour les causes"],
           ["Dirichlet et logique subjective [6]", "Distingue le taux estimé et la quantité de preuves", "Le point de départ est un choix", "Retenu pour les solutions"],
           ["Raisonnement à partir de cas [7]", "Utile dès les premiers cas, facile à comprendre", "Ne produit pas de probabilité", "Retenu pour les cas similaires"]], [3.7, 4.2, 5.1, 3])
    para("Ces approches ne répondent pas à la même question. Nous ne les mélangeons donc pas dans un score unique : chacune a son écran et son explication.")
    h2("Trois niveaux séparés")
    figure(FIG / "couches.png", "couches", "des faits aux connaissances", 15)
    para("Les **faits** sont enregistrés par des personnes. Les **preuves** sont les décisions qui respectent les règles de validation. Les **connaissances** sont recalculées à chaque lecture : aucun score n'est saisi ni stocké, il ne peut donc pas contredire les preuves. Cette séparation rejoint l'idée, classique en gestion des connaissances [8], que le savoir personnel doit être rendu explicite avant d'être partagé.")

    h1("De la réparation à la preuve")
    h2("Terminé ne veut pas dire réussi")
    para("C'est la règle centrale du projet. À la fin d'une intervention, la réparation entre dans une **période d'observation** dont la durée dépend du type de machine : 14 jours pour un compresseur dans nos données de démonstration.")
    figure(FIG / "validation.png", "validation", "comment une réparation devient une preuve (principaux chemins)", 15.5)
    h2("Règles de décision")
    table("regles", "règles de validation", ["Situation", "Effet"],
          [["Le technicien constate « partiel » ou « non résolu »", "Succès partiel ou échec, compté tout de suite"],
           ["Le technicien déclare « résolu »", "Rien n'est compté avant la fin de la période"],
           ["Période finie ; le demandeur confirme, ou un responsable ou expert enregistre une mesure", "Succès complet"],
           ["Période finie ; personne ne répond", "« Non confirmé » : **le silence n'est jamais un succès**"],
           ["Retour signalé, pas encore examiné", "« Contesté » : la réparation sort du calcul"],
           ["Même panne, **pendant** la période", "« Problème revenu », compté comme un échec ; remplace un succès éventuel"],
           ["Même panne, **après** la période", "Le succès reste ; le retour alimente seulement le taux de récidive"],
           ["Panne différente", "La réparation n'est pas mise en cause"],
           ["Impossible de trancher, pendant la période", "« Non concluant » : ne compte pas"]], [8.2, 7.8])
    para("La distinction entre *pendant* et *après* la période évite de punir un joint qui a tenu un an. La période répond à la question « la réparation a-t-elle fonctionné ? », le taux de récidive à la question « combien de temps tient-elle ? ».")
    h2("Un historique qu'on ne réécrit pas")
    para("Une décision peut être remplacée par une nouvelle, jamais modifiée. De même, une solution déjà utilisée est figée : la corriger crée une nouvelle version, et les anciens résultats restent attachés à l'ancien texte.")
    figure(SHOTS / "followup.png", "followup", "l'employé confirme que la réparation tient, ou signale le retour du problème", 13.5)

    h1("Modèles de calcul")
    h2("Fiabilité d'une solution")
    para("Chaque réparation validée a l'un des trois résultats suivants : succès complet, succès partiel, échec (ou retour). Ces trois proportions suivent une distribution de Dirichlet. Pour le résultat *k*, observé *nₖ* fois sur *N* réparations :")
    equation("estimation(k) = ", ("nₖ + 2 · aₖ", "N + 2"))
    para("Les *aₖ* sont les valeurs de départ : 50 % pour le succès complet, 25 % pour chacun des deux autres. Le nombre 2 est leur poids : elles pèsent autant que deux réparations. Dès que les résultats s'accumulent, leur influence disparaît.")
    para("L'incertitude n'est **pas** un quatrième résultat possible. C'est la largeur de la distribution du taux de succès complet, qui suit une loi Bêta. Nous affichons l'intervalle qui contient 95 % de cette distribution.")
    figure(FIG / "intervalles.png", "intervalles", "le même type de calcul avec de plus en plus de preuves (sans avis d'expert)", 14.5)
    para("« 3 succès » et « 45 succès, 5 échecs » ont des taux proches (80 % et 88 %), mais le premier intervalle va de 40 à 99 % et le second de 79 à 96 %. Un pourcentage seul cacherait cette différence.")
    h3("Lecture en logique subjective")
    para("Jøsang [6] montre qu'une telle distribution équivaut à une *opinion* : la croyance vaut nₖ / (N + 2) et la masse d'incertitude 2 / (N + 2). L'estimation est la croyance augmentée de la part aₖ de l'incertitude. Avec 0 réparation l'incertitude vaut 1 ; avec 8 réparations elle vaut 0,2.")
    h3("Rôle des experts")
    para("Un avis d'expert déplace seulement la valeur de départ du succès complet, entre 20 % (tous opposés) et 80 % (tous favorables). Il n'est jamais compté comme une réparation. Un expert peut donc éclairer le début, pas contredire durablement les faits.")
    note("**Exemple tiré de la démonstration.** « Resserrer la bride de sortie » a 2 succès complets et 3 échecs, et un expert s'y oppose (départ à 20 %). Succès complet : (2 + 2 × 0,20) / (5 + 2) = 34 %. Succès partiel : (0 + 2 × 0,40) / 7 = 11 %. Échec : (3 + 2 × 0,40) / 7 = 54 %. L'application affiche ces valeurs, l'intervalle de 7 à 70 % et l'étiquette « résultats contradictoires ».")
    figure(SHOTS / "solution.png", "solution", "fiche d'une solution : estimation, intervalle et preuves (données simulées)", 14, (0, 0, 1, 0.64))
    h2("Classement des causes possibles")
    para("Une panne peut avoir plusieurs causes. Nous utilisons donc un modèle « oui ou non » **par cause**, et non un modèle unique dont les probabilités devraient totaliser 100 %. Pour chaque cause :")
    equation("cote finale = ", ("cas avec la cause + 1", "cas sans la cause + 1"), " × ∏ ", ("P(symptôme | cause)", "P(symptôme | pas cette cause)"))
    para("La probabilité affichée vaut cote / (1 + cote). Les probabilités des symptômes sont apprises sur les pannes résolues du même type de machine, avec le lissage (k + 1) / (n + 2), qui évite de conclure « impossible » après quelques cas. Les règles importantes sont les suivantes :")
    bullets("un symptôme **non vérifié** est ignoré, jamais lu comme absent ;",
            "une cause **écartée** disparaît, et le modèle n'apprend alors que des cas sans cette cause ;",
            "une panne jugée identique à la précédente n'est pas apprise deux fois ;",
            "sous 10 cas résolus, aucun classement n'est affiché ; les cas similaires restent disponibles.")
    h3("Éviter de compter deux fois le même indice")
    para("Bayes naïf suppose les symptômes indépendants. « Sifflement près de la sortie » et « air senti à la main » décrivent pourtant la même fuite. Les symptômes d'un même *phénomène* se partagent donc une seule voix : avec deux symptômes, chacun pèse la moitié (racine carrée de son rapport).")
    note("**Exemple de calcul (valeurs choisies).** Sur 10 cas, 4 ont la cause « joint usé ». Cote de départ : (4 + 1) / (6 + 1) = 0,71. Le sifflement a été vu dans 4 cas sur 4 avec cette cause et dans 1 sur 6 sans elle : son rapport vaut (5/6) / (2/8) = 3,33. La cote devient 2,38, soit **70 %**. Un second symptôme du même phénomène, avec le même rapport, ferait monter le calcul naïf à **89 %** ; avec le vote partagé, on reste à 70 %, car rien de nouveau n'a été appris.")
    h2("Cas similaires")
    para("La similarité de deux pannes est la part des phénomènes présents qu'elles ont en commun. Un même symptôme compte entièrement ; deux symptômes différents du même phénomène comptent pour moitié. Les cinq cas les plus proches sont proposés, à partir de 30 % de similarité, en favorisant à égalité la même machine.")
    h2("Prochain contrôle utile")
    para("Le système propose le symptôme non vérifié qui sépare le mieux les deux premières causes, c'est-à-dire celui dont la probabilité diffère le plus entre elles. Si aucun écart ne dépasse 20 points, il ne propose rien.")
    figure(SHOTS / "diagnosis.png", "diagnosis", "écran de diagnostic : symptômes, prochain contrôle et causes suggérées (données simulées)", 14.5)

    h1("Conception et réalisation")
    h2("Architecture")
    para("L'application respecte les contraintes du cours : Java 17, Jakarta Servlet 6, JSP et JSTL, Hibernate 6.5, PostgreSQL et Tomcat 10.1, sans Spring Boot ni service payant.")
    figure(FIG / "architecture.png", "architecture", "architecture en couches", 13.5)
    para("Le paquet *knowledge* ne contient que des calculs : il ne connaît ni la base ni le web. On peut donc vérifier chaque formule à la main, et l'évaluation exécute exactement le code utilisé par l'application.")
    h2("Modèle de données")
    para("Le module ajoute douze tables et une seule colonne facultative à une table existante ; aucune donnée existante n'est modifiée.")
    table("tables", "tables du module", ["Groupe", "Tables", "Contenu"],
          [["Référentiel", "equipment_types, expert_qualifications, symptoms, causes", "Types de machines et durée d'observation, experts, vocabulaire commun"],
           ["Solutions", "solutions, expert_reviews", "Fiches versionnées et avis d'experts"],
           ["Faits", "symptom_observations, cause_hypotheses, repair_attempts, outcome_feedback, recurrences", "Ce qui a été observé, essayé, confirmé ou signalé"],
           ["Preuves", "outcome_decisions", "Une seule décision courante par réparation"]], [2.6, 6.9, 6.5])
    h2("Intégrité garantie par la base")
    para("Une règle écrite seulement en Java peut être contournée par un autre programme. PostgreSQL la vérifie donc une seconde fois :")
    bullets("des **clés étrangères composées** garantissent que la confirmation citée concerne bien la même réparation ;",
            "des **index uniques partiels** imposent une seule décision courante par réparation et une seule cause principale par demande ;",
            "des **triggers** refusent un succès complet sans confirmation indépendante, et toute modification d'une preuve.")
    para("Nos tests tentent volontairement ces fraudes en SQL direct et vérifient qu'elles échouent.")
    h2("Sécurité et concurrence")
    bullets("mots de passe hachés avec BCrypt et blocage temporaire après cinq échecs de connexion ;",
            "jeton CSRF sur chaque formulaire, sorties HTML échappées, requêtes paramétrées ;",
            "droits vérifiés côté serveur, y compris quand on saisit l'adresse à la main ;",
            "verrouillage optimiste : si deux responsables tranchent le même litige en même temps, un seul est accepté.")
    h2("Suivi automatique et analyses")
    para("À la fin de la période, une tâche demande à l'auteur du signalement si la réparation tient, puis le relance une seule fois sept jours plus tard. Les responsables disposent d'une page d'analyses : pannes qui reviennent, solutions contradictoires et savoir-faire détenu par une seule personne.")
    figure(SHOTS / "insights.png", "insights", "analyses pour le responsable (données simulées)", 14, (0, 0, 1, 0.9))

    h1("Tests et évaluation")
    h2("Tests logiciels")
    table("tests", "tests automatisés, tous réussis lors de la dernière exécution", ["Type", "Nombre", "Objet"],
          [["Unitaires", "69", "Formules comparées à des calculs faits à la main, règles de validation, délais, rapports"],
           ["Intégration PostgreSQL", "43", "Cycle complet d'une preuve, droits, accès simultanés, tentatives de fraude en SQL, migrations"]], [4, 2.2, 9.8])
    para("Nous avons aussi contrôlé 32 pages avec cinq comptes, soit 160 accès : les pages interdites répondent 403 et aucune erreur de serveur n'est apparue. Les écrans principaux ont été vérifiés sur ordinateur, et quatre d'entre eux en largeur mobile.")
    h2("Protocole de l'évaluation")
    note("**Toutes les données de ce chapitre sont simulées.** Elles montrent comment le modèle se comporte dans des conditions connues. Elles ne prouvent pas sa performance dans une usine réelle.")
    para("Un programme crée des usines fictives ayant chacune 6 causes, 12 symptômes et 7 phénomènes, avec des probabilités tirées au hasard. Pour chaque taille d'apprentissage, il simule 200 usines et teste 200 pannes nouvelles dans chacune. La simulation contredit volontairement les hypothèses du modèle :")
    bullets("les symptômes d'un même phénomène dépendent les uns des autres ;", "35 % des symptômes ne sont pas vérifiés et 5 % des observations sont fausses ;",
            "jusqu'à 10 % des pannes ont une seconde cause ;", "8 % des causes confirmées dans l'historique sont attribuées au hasard.")
    para("Le seuil de 10 cas a été choisi sur des usines de réglage. Tous les résultats suivants, sauf mention contraire, viennent de 200 **autres** usines par taille.")
    h2("Trouve-t-on la bonne cause ?")
    figure(FIG / "classement.png", "classement", "part des pannes dont la première suggestion est une vraie cause (simulation)", 15)
    table("resultats", "première suggestion correcte, usines de test", ["Cas résolus", "Plus fréquente", "Cas similaires", "Facteurs de certitude", "Modèle retenu"],
          [["10", "40,7 %", "46,9 %", "47,9 %", "**49,9 %**"], ["20", "41,3 %", "50,6 %", "53,4 %", "**55,6 %**"],
           ["50", "43,4 %", "54,2 %", "59,1 %", "**61,2 %**"], ["200", "44,8 %", "57,0 %", "64,2 %", "**65,4 %**"]], [2.6, 3.2, 3.2, 3.8, 3.2], 4)
    para("Le gain sur la cause la plus fréquente est net. Le gain sur les facteurs de certitude est **faible mais régulier** : 2,0 points à 10 cas (erreur type 0,35) et 1,2 point à 200 cas (erreur type 0,16). Ces facteurs sont notre propre version, apprise sur les mêmes cas ; dans MYCIN, ils étaient donnés par des experts. Une vraie cause figure parmi les trois premières suggestions dans 83 % des pannes à 10 cas et 93 % à 200 cas.")
    h2("Peut-on croire la probabilité affichée ?")
    figure(FIG / "calibration.png", "calibration", "probabilité affichée et fréquence observée (simulation)", 15.5)
    para("Un modèle bien calibré suit la diagonale. À 10 cas, il est **trop sûr de lui** : quand il annonce environ 94 %, il n'a raison que dans 75 % des cas. À 50 cas l'écart est réduit (94 % annoncés, 90 % observés) ; à 200 il a presque disparu. C'est pourquoi l'écran affiche des mots (« probable », « peu probable ») et prévient que le classement n'est qu'un indice sous 50 cas.")
    para("Le score de Brier [9] mesure l'erreur des probabilités ; plus il est bas, mieux c'est. Sur les usines de réglage, 10 est la plus petite taille testée où le modèle fait mieux que les fréquences seules, et de très peu : 0,1434 contre 0,1440. Sur les usines de test, l'écart est un peu plus grand (0,1286 contre 0,1337). Dix cas sont donc un minimum, pas une garantie.")
    h3("Effet du vote partagé")
    para("Partager la voix entre symptômes d'un même phénomène **n'améliore pas** le classement : la différence est nulle aux erreurs près. En revanche, les probabilités deviennent plus justes : l'erreur de calibration passe de 2,1 à 0,5 point à 200 cas. La simulation fournit ici les vrais phénomènes, ce qui favorise cette méthode.")
    h2("Peut-on croire l'intervalle de fiabilité ?")
    figure(FIG / "couverture.png", "couverture", "part des intervalles à 95 % qui contiennent le taux réel (simulation)", 15)
    para("Quand les réparations sont indépendantes, l'intervalle contient bien le taux réel dans 95 % des cas. Cela vérifie le calcul, mais ce n'est pas une preuve extérieure : les taux simulés suivent la même distribution de départ que le modèle, et les succès partiels ne sont pas simulés.")
    para("Quand les réparations sont groupées par machine, la couverture tombe entre 86 et 89 % à partir de cinq réparations : cinq réparations sur un même compresseur apportent moins d'information que cinq compresseurs. L'application affiche donc toujours le nombre de machines à côté du nombre de réparations.")
    para("Enfin, un avis d'expert juste réduit l'erreur au début (13,5 points au lieu de 19,7 après une réparation) et un avis faux l'augmente (36,6 points). Après 50 réparations, l'influence est négligeable dans les deux sens.")

    h1("Limites et perspectives")
    h2("Limites")
    bullets("**Données simulées.** Ni l'évaluation ni la démonstration ne reposent sur des pannes réelles.",
            "**Réparations combinées.** Si deux solutions sont appliquées ensemble, elles reçoivent le même résultat ; le système le signale sans pouvoir les départager.",
            "**Réponses déséquilibrées.** Les gens répondent plus volontiers quand la panne revient. Les réparations non confirmées peuvent donc cacher des succès.",
            "**Contrôle du technicien.** Les échecs et succès partiels reposent sur son seul constat.",
            "**Choix de conception.** Le poids 2, les bornes 20 et 80 % et le seuil de 10 cas sont raisonnables mais pas universels. L'administrateur peut régler le seuil, l'influence des avis et le vieillissement des résultats.",
            "**Vocabulaire.** La qualité dépend de listes de symptômes et de causes bien tenues.")
    h2("Perspectives")
    bullets("valider le modèle sur un historique réel, avec l'accord d'un service de maintenance ;",
            "corriger la trop grande confiance à petit effectif, par exemple par recalibration ;",
            "modéliser les différences entre machines avec un modèle bayésien hiérarchique ;",
            "proposer des actions préventives à partir des pannes récurrentes ;",
            "ajouter des codes QR sur les machines, des photos et la gestion des pièces détachées.")

    h1("Conclusion")
    para("MAINTENIX couvre le cycle complet de la maintenance et transforme les réparations en connaissances réutilisables. Son apport principal n'est pas de donner une réponse de plus, mais de dire sur quoi elle repose : combien de réparations, sur combien de machines, confirmées par qui, et avec quelle marge d'erreur.")
    para("L'évaluation simulée est encourageante et mesurée. Le modèle aide à trouver la cause et fait légèrement mieux que les facteurs de certitude, mais il reste trop sûr de lui avec peu de cas. Nous avons choisi de montrer cette limite dans l'interface. Pour une connaissance incertaine, savoir dire « je ne sais pas encore » fait partie du résultat.")

    h1("Références")
    for i, text in enumerate((
            "E. H. Shortliffe, B. G. Buchanan, « A model of inexact reasoning in medicine », *Mathematical Biosciences*, vol. 23, n° 3-4, 1975, p. 351-379.",
            "G. Shafer, *A Mathematical Theory of Evidence*, Princeton University Press, 1976.",
            "L. A. Zadeh, « Fuzzy sets », *Information and Control*, vol. 8, n° 3, 1965, p. 338-353.",
            "J. Pearl, *Probabilistic Reasoning in Intelligent Systems: Networks of Plausible Inference*, Morgan Kaufmann, 1988.",
            "P. Domingos, M. Pazzani, « On the optimality of the simple Bayesian classifier under zero-one loss », *Machine Learning*, vol. 29, 1997, p. 103-130.",
            "A. Jøsang, *Subjective Logic: A Formalism for Reasoning Under Uncertainty*, Springer, 2016.",
            "A. Aamodt, E. Plaza, « Case-based reasoning: foundational issues, methodological variations, and system approaches », *AI Communications*, vol. 7, n° 1, 1994, p. 39-59.",
            "I. Nonaka, H. Takeuchi, *The Knowledge-Creating Company*, Oxford University Press, 1995.",
            "G. W. Brier, « Verification of forecasts expressed in terms of probability », *Monthly Weather Review*, vol. 78, n° 1, 1950, p. 1-3."), 1):
        p = para(f"[{i}]\t{text}")
        p.paragraph_format.left_indent, p.paragraph_format.first_line_indent = Cm(1), Cm(-1)
        p.paragraph_format.tab_stops.add_tab_stop(Cm(1))

    h1("Annexe : reproduire la démonstration")
    h2("Lancer l'application")
    para("Sur le poste de développement, depuis le dossier du projet :")
    table("commandes", "commandes principales", ["Commande", "Effet"],
          [["scripts\\local.ps1 new-demo", "Crée une base de démonstration neuve"], ["scripts\\local.ps1 run", "Démarre la base et l'application sur http://127.0.0.1:8090/maintenix/"],
           ["scripts\\local.ps1 test", "Exécute les 112 tests sur une base isolée"], ["scripts\\local.ps1 evaluate", "Recalcule les résultats de l'évaluation"]], [6, 10])
    para("Pour une autre machine, suivre *docs/INSTALLATION_GUIDE.md*.")
    h2("Scénario de cinq minutes")
    for step in ("**tech2** ouvre la demande n° 5 « Compressor pressure drop », puis *Diagnosis and repairs*.",
                 "Marquer « Hissing near the outlet » et « Pressure drops during use » comme présents : les causes se classent et un contrôle est proposé.",
                 "Ouvrir *Why?* pour voir le poids de chaque symptôme, puis la solution la mieux étayée.",
                 "Comparer avec la solution « Tighten the outlet flange » : résultats contradictoires.",
                 "**manager** ouvre *Knowledge base*, puis *Validation* : trancher le retour signalé (« Same fault »). La fiabilité de « Replace the outlet gasket » passe de 84 % à 76 %.",
                 "**employee3** confirme, depuis son tableau de bord, qu'une réparation tient toujours."):
        runs(doc.add_paragraph(style="List Number"), step)


setup()
# The table of contents comes first, so its headings are read from this file.
source = Path(__file__).read_text(encoding="utf-8")
headings = number([(int(level), text) for level, text in re.findall(r'^    h([12])\("(.+?)"\)$', source, re.M)])
titles = iter([text for _, text in headings])
cover()
contents([(level, fr(text)) for level, text in headings])
body()
footer()
doc.save(OUT)
print(numbers, len(doc.paragraphs), "paragraphs")
