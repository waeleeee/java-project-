# Report and slides (French)

* `MAINTENIX_Rapport.docx`: report. In Word, accept the field update when it opens (or press Ctrl+A then F9) to fill in the page numbers of the table of contents.
* `MAINTENIX_Presentation.pptx`: 14 slides with speaker notes.

**To complete by hand:** every blank marked `[À COMPLÉTER : ...]` (names, university, department, supervisor, year), five in
the report and two on the first slide. Check the references against your library before submitting.

Every figure and result comes from simulated data. To rebuild after repeating the evaluation, run from the project root
(Python needs python-docx, matplotlib, scipy and Pillow; the slides need `target/maintenix`, created by `mvn package`).
Rebuilding overwrites both documents, including the blanks you filled in.

```
python docs/academic/sources/figures.py .local/fig
python docs/academic/sources/rapport.py .local/fig docs/academic/sources/captures docs/academic/MAINTENIX_Rapport.docx
java -Dfile.encoding=UTF-8 -cp "target/maintenix/WEB-INF/lib/*" docs/academic/sources/Slides.java .local/fig docs/academic/sources/captures docs/academic/MAINTENIX_Presentation.pptx .local/fig/slides
```
