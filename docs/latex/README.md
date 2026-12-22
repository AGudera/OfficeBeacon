# OfficeBeacon – Projektdokumentation

- [PDF, Revision 1.0 (22.12.2026)](OfficeBeacon.pdf)
- [LaTeX-Quelltext](OfficeBeacon.tex)

Die eigenständige A4-Dokumentation verwendet die Dokumentklasse `article` und enthält die technischen Hintergründe, Prinzipgrafiken, den Entwicklungs- und Verifikationsstand sowie die Prioritäten des Projekts. Sie ergänzt das übergeordnete README; die Dokumentrevision ist unabhängig von der Softwareversion.

## PDF erstellen

Mit einer vollständigen TeX-Live- oder MacTeX-Installation (einschließlich deutscher Sprachunterstützung, Charter, TikZ/PGF und der im Quelltext angegebenen Pakete):

```sh
cd docs/latex
latexmk -pdf -interaction=nonstopmode -halt-on-error OfficeBeacon.tex
```

Alternativ `pdflatex -interaction=nonstopmode -halt-on-error OfficeBeacon.tex` mindestens zweimal ausführen, bis Inhaltsverzeichnis und Querverweise stabil sind. Die Grafiken entstehen unmittelbar aus dem LaTeX-Quelltext; externe Bilddateien sind nicht erforderlich.

Die mitgelieferte PDF-Datei wurde kompiliert und visuell geprüft. LaTeX-Hilfsdateien werden nicht versioniert.
