# C64 BASIC Analyzer

A Java desktop tool for analysing Commodore 64 (and VIC-20) BASIC V2 program listings. It tokenises and parses a listing, reports metrics about the code, and draws radar charts that compare programs, authors and categories across a corpus of historical magazine listings.

COS700 Honours research project (Digital History).

## Repository layout

| Folder | Contents |
|---|---|
| `C64 BASIC compiler/` | The Java source code (lexer, parser, analyzer, GUI) |
| `BASIC Programs/` | The main corpus, one folder per category (Games, Utility, Graphic, ...) |
| `New BASIC Programs/` | Additional listings for testing |
| `New BASIC Programs (other sources)/` | Listings from other magazines and books |

## Requirements

- **Java JDK 11 or newer** (built and tested with a recent JDK). Check with `java -version` and `javac -version`.
- No external libraries. Only the standard Java library (Swing and `javax.xml`) is used.

## Running the program

All commands are run from inside the `C64 BASIC compiler` folder. The program finds the corpus in `../BASIC Programs` relative to that folder, so the working directory matters.

```bash
cd "C64 BASIC compiler"

# 1. Compile
javac *.java

# 2. Start the GUI
java MainGUI
```

On Windows, use the same commands in Command Prompt or PowerShell.

### Using the GUI

1. **Open** a BASIC listing (`.txt`), or type or paste one into the editor.
2. Click **Analyze** to tokenise and parse it. Lexical and syntax errors are underlined in the editor, and the metrics appear in the analysis panel.
3. Use **Options** to choose which analysis criteria are included.
4. Click **Radar Chart** to compare programs, categories or authors from the corpus. Charts can be saved as **PNG + CSV**.
5. **Export XML** saves the token stream of the current program.

### Category prediction (optional)

The category profiler and the "Determine Program Type" feature are switched off by default. To turn them on, start the GUI with:

```bash
java -Dc64.profiler=true MainGUI
```

## Command-line tools

Run these from the `C64 BASIC compiler` folder after compiling:

| Command | What it does |
|---|---|
| `java ParserDemo <file.txt> [--tree]` | Lexes and parses one listing and prints any errors (`--tree` also prints the syntax tree) |
| `java BasicAnalyzer` | Prints the analysis report for the token stream in `output.xml` |
| `java -Dc64.profiler=true CategoryProfiler [corpusDir] [outDir]` | Builds category profiles and writes `category_profiles.md` and `category_classification.csv` |
| `java CategoryPredictor [corpusDir] [testDir ...]` | Evaluates the category classifier with leave-one-listing-out cross-validation |

## Tests

The tests are plain Java classes with a `main` method (no JUnit needed), for example:

```bash
java LexerTest
java ParserTest
java TokenClassStringTest
```

Every `*Test.java` file can be run the same way.

## Corpus format

Each program is a plain-text `.txt` file containing the BASIC listing, one numbered line per line, for example:

```
10 POKE 53280,0
20 PRINT "HELLO"
30 GOTO 20
```

A program listed across several magazine parts is split into files named `Name_1.txt`, `Name_2.txt`, and so on. These parts are kept together during evaluation.
