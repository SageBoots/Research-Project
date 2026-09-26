# Author stylometric profiles

Each profile aggregates every program attributed to that author and runs it through the project's `Lexer`, deriving the same categories `AnalysisConfig` exposes (keyword usage, variable/string/comment density, operators, GOSUB/POKE/PEEK/SYS usage). Rates are per statement line so authors with one big program are comparable to authors with several small ones. "vs corpus avg" compares each rate to the corpus-wide average across all 111 BASIC-classified programs.

## Summary comparison

| Author | Programs | Lines | REM/line | GOSUB/line | POKE+PEEK+SYS/line | Strings/line | Vars/line | Colon/line |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Alexander Schindowski | 1 | 479 | 0.127 | 0.077 | 0.234 | 0.292 | 1.693 | 0.520 |
| Andreas Groebe | 1 | 444 | 0.036 | 0.000 | 0.000 | 0.439 | 2.311 | 0.709 |
| Andreas Koelbach | 1 | 447 | 0.143 | 0.000 | 0.000 | 0.483 | 2.716 | 0.953 |
| Andreas Lerch | 1 | 122 | 0.016 | 0.000 | 0.000 | 0.426 | 1.934 | 0.738 |
| Andreas Wurf | 1 | 172 | 0.140 | 0.052 | 0.087 | 0.605 | 1.657 | 0.657 |
| Andreas Zell | 1 | 76 | 0.092 | 0.000 | 0.000 | 0.013 | 0.145 | 0.079 |
| Arne Jansen | 1 | 718 | 0.121 | 0.000 | 0.003 | 0.273 | 1.531 | 0.712 |
| Bernd Bettermann | 2 | 189 | 0.127 | 0.000 | 0.000 | 0.153 | 2.238 | 0.725 |
| Bernhard Winkler | 1 | 481 | 0.125 | 0.193 | 0.021 | 0.630 | 2.356 | 0.840 |
| Bernward Bretthauer | 1 | 125 | 0.224 | 0.000 | 0.000 | 0.064 | 0.928 | 0.256 |
| Christoph Rockenstein | 1 | 16 | 0.000 | 0.000 | 0.000 | 0.938 | 4.938 | 2.063 |
| Claus Vigelius | 1 | 416 | 0.144 | 0.002 | 0.002 | 0.300 | 2.805 | 1.202 |
| D. Weineck | 4 | 573 | 0.145 | 0.000 | 0.009 | 0.026 | 4.351 | 0.134 |
| Disk-master | 1 | 153 | 0.216 | 0.000 | 0.000 | 0.052 | 0.163 | 0.190 |
| Engin Guelen | 1 | 41 | 0.293 | 0.000 | 0.000 | 0.122 | 2.854 | 0.366 |
| F. Lonczewski | 3 | 147 | 0.197 | 0.000 | 0.000 | 0.211 | 2.837 | 0.299 |
| Gebr. Haas | 2 | 166 | 0.343 | 0.000 | 0.000 | 0.102 | 1.542 | 0.361 |
| Guenther Reimuth | 3 | 264 | 0.193 | 0.000 | 0.000 | 0.193 | 1.277 | 0.235 |
| Harald Beine | 1 | 718 | 0.121 | 0.000 | 0.003 | 0.273 | 1.531 | 0.712 |
| Heinz Boeffel | 1 | 57 | 0.158 | 0.000 | 0.018 | 0.298 | 0.298 | 0.070 |
| Helmut Burgemeister | 1 | 562 | 0.130 | 0.000 | 0.000 | 0.185 | 2.760 | 0.802 |
| Herbert Kunz | 2 | 318 | 0.097 | 0.000 | 0.025 | 0.025 | 1.119 | 0.167 |
| Hhhagedorn | 1 | 100 | 0.140 | 0.000 | 0.030 | 0.120 | 0.580 | 0.340 |
| J. Push | 1 | 45 | 0.244 | 0.000 | 0.022 | 0.022 | 0.800 | 0.089 |
| Jan Kusch | 1 | 30 | 0.233 | 0.000 | 0.000 | 0.133 | 1.033 | 0.167 |
| Janlegenhausen | 1 | 30 | 0.433 | 0.000 | 0.000 | 0.033 | 0.367 | 0.167 |
| Joerg Materna | 1 | 55 | 0.182 | 0.000 | 0.018 | 0.036 | 0.909 | 0.073 |
| K. Russell | 1 | 54 | 0.019 | 0.000 | 0.000 | 0.444 | 0.889 | 0.278 |
| Klaus Kramer | 1 | 231 | 0.065 | 0.026 | 0.013 | 0.026 | 0.532 | 0.251 |
| Lars V. Olleschik | 1 | 383 | 0.157 | 0.000 | 0.000 | 0.368 | 2.781 | 0.804 |
| Manfred Selke | 1 | 29 | 0.414 | 0.000 | 0.000 | 0.034 | 1.000 | 0.310 |
| Martin Greilu | 1 | 15 | 0.067 | 0.000 | 0.000 | 0.600 | 7.467 | 3.200 |
| Martin Kloss Duesseldorf | 1 | 84 | 0.238 | 0.000 | 0.000 | 0.524 | 1.988 | 0.619 |
| Matan | 1 | 399 | 0.128 | 0.118 | 0.138 | 0.511 | 2.008 | 0.787 |
| Merk Ernst | 1 | 667 | 0.153 | 0.004 | 0.001 | 0.390 | 1.909 | 0.538 |
| N. Mann | 3 | 352 | 0.207 | 0.000 | 0.000 | 0.026 | 4.156 | 0.148 |
| Norbert Haas | 2 | 167 | 0.198 | 0.000 | 0.102 | 0.126 | 0.479 | 0.383 |
| O. Baake | 1 | 160 | 0.125 | 0.006 | 0.000 | 0.331 | 1.413 | 0.444 |
| Peter Falk | 3 | 882 | 0.092 | 0.059 | 0.101 | 0.348 | 1.291 | 0.375 |
| Peter Sprockhoff | 1 | 161 | 0.174 | 0.000 | 0.000 | 0.416 | 2.273 | 0.913 |
| Peter Zuser | 1 | 38 | 0.263 | 0.000 | 0.000 | 0.211 | 1.553 | 0.579 |
| Ralf Gutjahr | 1 | 416 | 0.144 | 0.002 | 0.002 | 0.300 | 2.805 | 1.202 |
| Ralph Babel | 1 | 18 | 0.056 | 0.000 | 0.000 | 0.222 | 2.889 | 1.167 |
| Robert Treichler | 1 | 283 | 0.219 | 0.000 | 0.000 | 0.353 | 2.922 | 0.410 |
| Spitzner | 1 | 249 | 0.068 | 0.044 | 0.000 | 0.402 | 1.325 | 0.422 |
| Thomas Strigl | 1 | 481 | 0.069 | 0.002 | 0.004 | 0.206 | 1.975 | 0.464 |
| Ulrich Grothaus | 1 | 124 | 0.161 | 0.016 | 0.008 | 0.210 | 2.702 | 0.685 |
| Uv Gaisberg | 1 | 28 | 0.250 | 0.000 | 0.000 | 0.071 | 1.000 | 0.179 |
| Uwe Klatt | 1 | 56 | 0.464 | 0.000 | 0.000 | 0.107 | 0.875 | 0.250 |
| Uwe Repplinger | 1 | 41 | 0.171 | 0.000 | 0.000 | 0.683 | 1.024 | 0.293 |
| Uwe Schoenewolf | 3 | 264 | 0.193 | 0.000 | 0.000 | 0.193 | 1.277 | 0.235 |
| Uwe Weiss | 1 | 312 | 0.064 | 0.000 | 0.000 | 0.128 | 3.760 | 0.821 |
| Volker Buehn | 1 | 175 | 0.229 | 0.000 | 0.000 | 0.326 | 2.726 | 0.857 |
| Volker Muecke | 3 | 92 | 0.065 | 0.087 | 0.065 | 0.272 | 1.935 | 1.054 |
| W. Hopf | 1 | 32 | 0.250 | 0.000 | 0.000 | 0.125 | 1.219 | 0.469 |
| Wolf-d.robrahn | 1 | 94 | 0.287 | 0.000 | 0.000 | 0.511 | 0.926 | 0.138 |

---

## Alexander Schindowski

**Programs (1):** Tiny forth compiler

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 479 | -- |
| Total tokens | 3596 | -- |
| Distinct variable names | 73 | -- |
| REM comments / line | 0.127 | about average |
| GOSUB / line | 0.077 | 4.1x higher than average |
| POKE+PEEK+SYS / line | 0.234 | 10.5x higher than average |
| String literals / line | 0.292 | about average |
| Variable refs / line | 1.693 | about average |
| Colon (multi-stmt lines) / line | 0.520 | about average |
| Avg lexical error rate | 0.1% | -- |

**Top keywords used:** POKE (107), IF (72), THEN (70), GOTO (48), FN (42), GOSUB (37), FOR (22), NEXT (22), DATA (21), PRINT (21)

**Operator mix:** `*` (9), `+` (36), `-` (2), `/` (5), `=` (195)

_Style notes: heavy POKE/PEEK/SYS usage suggests a machine-language / hardware-level focus; makes heavy use of subroutines (GOSUB)._

---

## Andreas Groebe

**Programs (1):** Fight like in Ancient Rome

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 444 | -- |
| Total tokens | 3943 | -- |
| Distinct variable names | 329 | -- |
| REM comments / line | 0.036 | 3.3x lower than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.439 | about average |
| Variable refs / line | 2.311 | about average |
| Colon (multi-stmt lines) / line | 0.709 | about average |
| Avg lexical error rate | 0.5% | -- |

**Top keywords used:** PRINT (156), RETURN (29), NEXT (8), INPUT (2), TO (2), DATA (1), END (1), FOR (1), GET (1), OR (1)

**Operator mix:** `*` (88), `+` (68), `-` (62), `/` (1), `=` (240)

_Style notes: sparsely commented code._

---

## Andreas Koelbach

**Programs (1):** Supersprite editor

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 447 | -- |
| Total tokens | 3924 | -- |
| Distinct variable names | 314 | -- |
| REM comments / line | 0.143 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.483 | 1.6x higher than average |
| Variable refs / line | 2.716 | about average |
| Colon (multi-stmt lines) / line | 0.953 | 1.7x higher than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (138), NEXT (21), RETURN (19), GET# (7), INPUT# (5), END (2), PRINT# (1)

**Operator mix:** `*` (17), `+` (40), `-` (12), `/` (1), `=` (299), `^` (16)

_Style notes: text/UI-heavy programs (dense string literal usage); compact style, packing multiple statements per line with ':'._

---

## Andreas Lerch

**Programs (1):** Race without a helmet

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 122 | -- |
| Total tokens | 955 | -- |
| Distinct variable names | 97 | -- |
| REM comments / line | 0.016 | 7.1x lower than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.426 | about average |
| Variable refs / line | 1.934 | about average |
| Colon (multi-stmt lines) / line | 0.738 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (47), NEXT (8), RETURN (6), CLR (1), RESTORE (1)

**Operator mix:** `*` (5), `+` (9), `-` (1), `/` (2), `=` (64)

_Style notes: sparsely commented code._

---

## Andreas Wurf

**Programs (1):** Read Error - Theory and Practice

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 172 | -- |
| Total tokens | 1536 | -- |
| Distinct variable names | 29 | -- |
| REM comments / line | 0.140 | about average |
| GOSUB / line | 0.052 | 2.7x higher than average |
| POKE+PEEK+SYS / line | 0.087 | 3.9x higher than average |
| String literals / line | 0.605 | 2.0x higher than average |
| Variable refs / line | 1.657 | about average |
| Colon (multi-stmt lines) / line | 0.657 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (55), RETURN (24), IF (17), THEN (17), TO (17), FOR (16), POKE (15), NEXT (13), PRINT# (12), CLOSE (9)

**Operator mix:** `*` (24), `+` (19), `-` (18), `=` (46)

_Style notes: heavy POKE/PEEK/SYS usage suggests a machine-language / hardware-level focus; makes heavy use of subroutines (GOSUB); text/UI-heavy programs (dense string literal usage)._

---

## Andreas Zell

**Programs (1):** Super Line

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 76 | -- |
| Total tokens | 1422 | -- |
| Distinct variable names | 8 | -- |
| REM comments / line | 0.092 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.013 | 23.0x lower than average |
| Variable refs / line | 0.145 | 13.5x lower than average |
| Colon (multi-stmt lines) / line | 0.079 | 6.9x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (66), END (2), NEXT (1), READ (1)

**Operator mix:** `+` (1), `=` (2)

_Style notes: prefers one statement per line._

---

## Arne Jansen

**Programs (1):** The search for the processor

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 718 | -- |
| Total tokens | 8025 | -- |
| Distinct variable names | 305 | -- |
| REM comments / line | 0.121 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.003 | 8.0x lower than average |
| String literals / line | 0.273 | about average |
| Variable refs / line | 1.531 | about average |
| Colon (multi-stmt lines) / line | 0.712 | about average |
| Avg lexical error rate | 0.5% | -- |

**Top keywords used:** PRINT (183), DATA (97), NEXT (56), RETURN (25), TI$ (5), POKE (2), CLR (1)

**Operator mix:** `*` (23), `+` (40), `-` (22), `/` (3), `=` (266)

_Style notes: metrics are close to the corpus average across the board._

---

## Bernd Bettermann

**Programs (2):** Chess for the C64 - machine routines; Chess for the C64 - main program

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 189 | -- |
| Total tokens | 2306 | -- |
| Distinct variable names | 95 | -- |
| REM comments / line | 0.127 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.153 | 2.0x lower than average |
| Variable refs / line | 2.238 | about average |
| Colon (multi-stmt lines) / line | 0.725 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (30), PRINT (13), RETURN (7), STEP (5), END (3), INPUT (1), NEXT (1), RESTORE (1)

**Operator mix:** `*` (3), `+` (9), `-` (5), `/` (2), `=` (102)

_Style notes: metrics are close to the corpus average across the board._

---

## Bernhard Winkler

**Programs (1):** The perfect disk sorter

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 481 | -- |
| Total tokens | 4999 | -- |
| Distinct variable names | 100 | -- |
| REM comments / line | 0.125 | about average |
| GOSUB / line | 0.193 | 10.1x higher than average |
| POKE+PEEK+SYS / line | 0.021 | about average |
| String literals / line | 0.630 | 2.1x higher than average |
| Variable refs / line | 2.356 | about average |
| Colon (multi-stmt lines) / line | 0.840 | 1.5x higher than average |
| Avg lexical error rate | 0.7% | -- |

**Top keywords used:** PRINT (202), THEN (150), IF (147), GOSUB (93), RETURN (60), NEXT (38), FOR (37), TO (37), GOTO (36), PRINT# (34)

**Operator mix:** `*` (18), `+` (51), `-` (19), `/` (2), `=` (395)

_Style notes: makes heavy use of subroutines (GOSUB); text/UI-heavy programs (dense string literal usage); compact style, packing multiple statements per line with ':'._

---

## Bernward Bretthauer

**Programs (1):** Copy program for relative files

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 125 | -- |
| Total tokens | 3604 | -- |
| Distinct variable names | 56 | -- |
| REM comments / line | 0.224 | 1.9x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.064 | 4.7x lower than average |
| Variable refs / line | 0.928 | 2.1x lower than average |
| Colon (multi-stmt lines) / line | 0.256 | 2.1x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (18), IF (7), THEN (6), PRINT (5), END (2), PRINT# (2), READ (1), RESTORE (1)

**Operator mix:** `+` (1), `-` (1), `=` (5)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Christoph Rockenstein

**Programs (1):** Competition Screen page Top programs on one screen - X Equation

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 16 | -- |
| Total tokens | 237 | -- |
| Distinct variable names | 40 | -- |
| REM comments / line | 0.000 | 100.0x lower than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.938 | 3.1x higher than average |
| Variable refs / line | 4.938 | 2.5x higher than average |
| Colon (multi-stmt lines) / line | 2.063 | 3.8x higher than average |
| Avg lexical error rate | 0.4% | -- |

**Top keywords used:** PRINT (7), NEXT (3), RUN (2), END (1), INPUT (1)

**Operator mix:** `*` (2), `+` (3), `-` (1), `/` (1), `=` (17)

_Style notes: sparsely commented code; text/UI-heavy programs (dense string literal usage); compact style, packing multiple statements per line with ':'._

---

## Claus Vigelius

**Programs (1):** Crown No1

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 416 | -- |
| Total tokens | 6221 | -- |
| Distinct variable names | 413 | -- |
| REM comments / line | 0.144 | about average |
| GOSUB / line | 0.002 | 7.9x lower than average |
| POKE+PEEK+SYS / line | 0.002 | 9.2x lower than average |
| String literals / line | 0.300 | about average |
| Variable refs / line | 2.805 | about average |
| Colon (multi-stmt lines) / line | 1.202 | 2.2x higher than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** RETURN (35), PRINT (31), NEXT (26), DATA (3), GOTO (2), GOSUB (1), INPUT (1), POKE (1)

**Operator mix:** `*` (6), `+` (27), `/` (7), `=` (381)

_Style notes: compact style, packing multiple statements per line with ':'._

---

## D. Weineck

**Programs (4):** Copy with ease- Super Copy; MSE - Typing made safe and easy; SMON Part 3; Typing made safe and easy

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 573 | -- |
| Total tokens | 15281 | -- |
| Distinct variable names | 101 | -- |
| REM comments / line | 0.145 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.009 | 2.5x lower than average |
| String literals / line | 0.026 | 11.6x lower than average |
| Variable refs / line | 4.351 | 2.2x higher than average |
| Colon (multi-stmt lines) / line | 0.134 | 4.1x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (292), PRINT (14), NEXT (10), IF (7), END (6), FOR (6), POKE (5), THEN (5), TO (4), DIM (3)

**Operator mix:** `*` (4), `+` (20), `=` (56)

_Style notes: prefers one statement per line._

---

## Disk-master

**Programs (1):** Floppy Disk Master

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 153 | -- |
| Total tokens | 3499 | -- |
| Distinct variable names | 7 | -- |
| REM comments / line | 0.216 | 1.8x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.052 | 5.8x lower than average |
| Variable refs / line | 0.163 | 12.0x lower than average |
| Colon (multi-stmt lines) / line | 0.190 | 2.9x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (118), PRINT (6), IF (4), THEN (4), PRINT# (3), READ (3), END (2), FOR (2), NEXT (2), TO (2)

**Operator mix:** `+` (1), `=` (8)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Engin Guelen

**Programs (1):** The search for synthetic

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 41 | -- |
| Total tokens | 350 | -- |
| Distinct variable names | 78 | -- |
| REM comments / line | 0.293 | 2.5x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.122 | 2.5x lower than average |
| Variable refs / line | 2.854 | about average |
| Colon (multi-stmt lines) / line | 0.366 | about average |
| Avg lexical error rate | 1.1% | -- |

**Top keywords used:** DATA (3), PRINT (3), NEXT (2), INPUT (1), RETURN (1), RIGHT (1), RUN (1), STOP (1)

**Operator mix:** `*` (1), `+` (2), `-` (6), `/` (2), `=` (14), `^` (1)

_Style notes: comment-heavy, well-documented style._

---

## F. Lonczewski

**Programs (3):** Checksum C64; Checksum VC20; New check number 64

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 147 | -- |
| Total tokens | 1589 | -- |
| Distinct variable names | 68 | -- |
| REM comments / line | 0.197 | 1.7x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.211 | about average |
| Variable refs / line | 2.837 | about average |
| Colon (multi-stmt lines) / line | 0.299 | 1.8x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (54), PRINT (25), END (9), NEW (3), RETURN (3), NEXT (2)

**Operator mix:** `*` (9), `+` (12), `=` (29)

_Style notes: comment-heavy, well-documented style._

---

## Gebr. Haas

**Programs (2):** Four pseudo-VICs with 32 sprites 1; Four pseudo-VICs with 32 sprites 2

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 166 | -- |
| Total tokens | 2160 | -- |
| Distinct variable names | 66 | -- |
| REM comments / line | 0.343 | 2.9x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.102 | 3.0x lower than average |
| Variable refs / line | 1.542 | about average |
| Colon (multi-stmt lines) / line | 0.361 | 1.5x lower than average |
| Avg lexical error rate | 0.1% | -- |

**Top keywords used:** PRINT (10), READ (4), RESTORE (3), AND (2), END (2), OR (2), IF (1), INPUT (1), LOAD (1), SAVE (1)

**Operator mix:** `*` (33), `+` (24), `-` (1), `/` (4), `=` (33), `^` (1)

_Style notes: comment-heavy, well-documented style._

---

## Guenther Reimuth

**Programs (3):** Hypra-Load times four 1; Hypra-Load times four 2; Hypra-Load times four 3

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 264 | -- |
| Total tokens | 3874 | -- |
| Distinct variable names | 86 | -- |
| REM comments / line | 0.193 | 1.6x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.193 | 1.6x lower than average |
| Variable refs / line | 1.277 | 1.5x lower than average |
| Colon (multi-stmt lines) / line | 0.235 | 2.3x lower than average |
| Avg lexical error rate | 0.4% | -- |

**Top keywords used:** PRINT (20), PRINT# (20), NEXT (6), GET# (5), CLR (2), INPUT# (2), RETURN (2), DATA (1), END (1), INPUT (1)

**Operator mix:** `*` (4), `+` (16), `-` (3), `=` (66)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Harald Beine

**Programs (1):** The search for the processor

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 718 | -- |
| Total tokens | 8025 | -- |
| Distinct variable names | 305 | -- |
| REM comments / line | 0.121 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.003 | 8.0x lower than average |
| String literals / line | 0.273 | about average |
| Variable refs / line | 1.531 | about average |
| Colon (multi-stmt lines) / line | 0.712 | about average |
| Avg lexical error rate | 0.5% | -- |

**Top keywords used:** PRINT (183), DATA (97), NEXT (56), RETURN (25), TI$ (5), POKE (2), CLR (1)

**Operator mix:** `*` (23), `+` (40), `-` (22), `/` (3), `=` (266)

_Style notes: metrics are close to the corpus average across the board._

---

## Heinz Boeffel

**Programs (1):** Software-based gluing

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 57 | -- |
| Total tokens | 705 | -- |
| Distinct variable names | 4 | -- |
| REM comments / line | 0.158 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.018 | about average |
| String literals / line | 0.298 | about average |
| Variable refs / line | 0.298 | 6.6x lower than average |
| Colon (multi-stmt lines) / line | 0.070 | 7.8x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (27), PRINT (18), FOR (1), GET (1), IF (1), NEW (1), NEXT (1), POKE (1), READ (1), THEN (1)

**Operator mix:** `=` (1)

_Style notes: prefers one statement per line._

---

## Helmut Burgemeister

**Programs (1):** Apocalypse Now

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 562 | -- |
| Total tokens | 6842 | -- |
| Distinct variable names | 352 | -- |
| REM comments / line | 0.130 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.185 | 1.6x lower than average |
| Variable refs / line | 2.760 | about average |
| Colon (multi-stmt lines) / line | 0.802 | about average |
| Avg lexical error rate | 0.8% | -- |

**Top keywords used:** PRINT (85), RETURN (60), NEXT (36), TI$ (4), DATA (2), LEFT (2), THEN (2), END (1)

**Operator mix:** `*` (73), `+` (73), `-` (7), `/` (20), `=` (368)

_Style notes: metrics are close to the corpus average across the board._

---

## Herbert Kunz

**Programs (2):** toolkit 1; toolkit 2

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 318 | -- |
| Total tokens | 4733 | -- |
| Distinct variable names | 110 | -- |
| REM comments / line | 0.097 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.025 | about average |
| String literals / line | 0.025 | 12.0x lower than average |
| Variable refs / line | 1.119 | 1.7x lower than average |
| Colon (multi-stmt lines) / line | 0.167 | 3.3x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** NEXT (8), POKE (8), STOP (8), TO (8)

**Operator mix:** `+` (8), `=` (24)

_Style notes: prefers one statement per line._

---

## Hhhagedorn

**Programs (1):** Image storage

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 100 | -- |
| Total tokens | 1293 | -- |
| Distinct variable names | 17 | -- |
| REM comments / line | 0.140 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.030 | about average |
| String literals / line | 0.120 | 2.5x lower than average |
| Variable refs / line | 0.580 | 3.4x lower than average |
| Colon (multi-stmt lines) / line | 0.340 | 1.6x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (62), PRINT (22), THEN (10), IF (8), END (2), GOTO (2), POKE (2), READ (2), AND (1), CLR (1)

**Operator mix:** `*` (1), `+` (3), `-` (2), `=` (17)

_Style notes: metrics are close to the corpus average across the board._

---

## J. Push

**Programs (1):** View BAM

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 45 | -- |
| Total tokens | 1142 | -- |
| Distinct variable names | 24 | -- |
| REM comments / line | 0.244 | 2.1x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.022 | about average |
| String literals / line | 0.022 | 13.6x lower than average |
| Variable refs / line | 0.800 | 2.4x lower than average |
| Colon (multi-stmt lines) / line | 0.089 | 6.1x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** END (1), FOR (1), IF (1), NEXT (1), POKE (1), PRINT (1), READ (1), THEN (1), TO (1)

**Operator mix:** `+` (1), `=` (2)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Jan Kusch

**Programs (1):** Autostart with reverse gear 1

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 30 | -- |
| Total tokens | 575 | -- |
| Distinct variable names | 23 | -- |
| REM comments / line | 0.233 | 2.0x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.133 | 2.3x lower than average |
| Variable refs / line | 1.033 | 1.9x lower than average |
| Colon (multi-stmt lines) / line | 0.167 | 3.3x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (2), ASC (1), END (1), NEW (1), NEXT (1)

**Operator mix:** `+` (3), `=` (3)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Janlegenhausen

**Programs (1):** User port display

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 30 | -- |
| Total tokens | 388 | -- |
| Distinct variable names | 9 | -- |
| REM comments / line | 0.433 | 3.7x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.033 | 9.1x lower than average |
| Variable refs / line | 0.367 | 5.3x lower than average |
| Colon (multi-stmt lines) / line | 0.167 | 3.3x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (14), NEXT (1), STOP (1)

**Operator mix:** `+` (1), `=` (2)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Joerg Materna

**Programs (1):** DATA generator

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 55 | -- |
| Total tokens | 1729 | -- |
| Distinct variable names | 36 | -- |
| REM comments / line | 0.182 | 1.6x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.018 | about average |
| String literals / line | 0.036 | 8.3x lower than average |
| Variable refs / line | 0.909 | 2.2x lower than average |
| Colon (multi-stmt lines) / line | 0.073 | 7.5x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (3), FOR (1), IF (1), NEXT (1), POKE (1), READ (1), THEN (1), TO (1)

**Operator mix:** `+` (1), `=` (2)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## K. Russell

**Programs (1):** KEYS

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 54 | -- |
| Total tokens | 1159 | -- |
| Distinct variable names | 36 | -- |
| REM comments / line | 0.019 | 6.3x lower than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.444 | about average |
| Variable refs / line | 0.889 | 2.2x lower than average |
| Colon (multi-stmt lines) / line | 0.278 | 2.0x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (23), NEXT (2), END (1)

**Operator mix:** `+` (1), `=` (5)

_Style notes: sparsely commented code._

---

## Klaus Kramer

**Programs (1):** Printing like a painting

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 231 | -- |
| Total tokens | 5296 | -- |
| Distinct variable names | 22 | -- |
| REM comments / line | 0.065 | 1.8x lower than average |
| GOSUB / line | 0.026 | about average |
| POKE+PEEK+SYS / line | 0.013 | 1.7x lower than average |
| String literals / line | 0.026 | 11.6x lower than average |
| Variable refs / line | 0.532 | 3.7x lower than average |
| Colon (multi-stmt lines) / line | 0.251 | 2.2x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (150), IF (20), THEN (20), PRINT# (10), FOR (6), GOSUB (6), TO (6), NEXT (5), PRINT (4), AND (3)

**Operator mix:** `+` (10), `=` (42)

_Style notes: prefers one statement per line._

---

## Lars V. Olleschik

**Programs (1):** Naval warfare by telephone

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 383 | -- |
| Total tokens | 3418 | -- |
| Distinct variable names | 191 | -- |
| REM comments / line | 0.157 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.368 | about average |
| Variable refs / line | 2.781 | about average |
| Colon (multi-stmt lines) / line | 0.804 | about average |
| Avg lexical error rate | 0.3% | -- |

**Top keywords used:** PRINT (98), NEXT (43), PRINT# (8), GET# (7), RETURN (3), THEN (3), END (1)

**Operator mix:** `*` (28), `+` (37), `-` (4), `=` (314)

_Style notes: metrics are close to the corpus average across the board._

---

## Manfred Selke

**Programs (1):** Troubleshooting made easy LIST-STOP

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 29 | -- |
| Total tokens | 502 | -- |
| Distinct variable names | 21 | -- |
| REM comments / line | 0.414 | 3.5x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.034 | 8.8x lower than average |
| Variable refs / line | 1.000 | 2.0x lower than average |
| Colon (multi-stmt lines) / line | 0.310 | 1.8x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** CLR (1), END (1), NEW (1)

**Operator mix:** `+` (1), `=` (4)

_Style notes: comment-heavy, well-documented style._

---

## Martin Greilu

**Programs (1):** Competition Screen page Top programs on one screen - Blockbusters

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 15 | -- |
| Total tokens | 361 | -- |
| Distinct variable names | 48 | -- |
| REM comments / line | 0.067 | 1.8x lower than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.600 | 2.0x higher than average |
| Variable refs / line | 7.467 | 3.8x higher than average |
| Colon (multi-stmt lines) / line | 3.200 | 5.9x higher than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** NEXT (3), PRINT (1)

**Operator mix:** `*` (5), `+` (19), `-` (2), `/` (2), `=` (40)

_Style notes: text/UI-heavy programs (dense string literal usage); compact style, packing multiple statements per line with ':'._

---

## Martin Kloss Duesseldorf

**Programs (1):** User port keyboard

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 84 | -- |
| Total tokens | 1314 | -- |
| Distinct variable names | 78 | -- |
| REM comments / line | 0.238 | 2.0x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.524 | 1.7x higher than average |
| Variable refs / line | 1.988 | about average |
| Colon (multi-stmt lines) / line | 0.619 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (8), PRINT# (3), NEXT (2), RUN (2), CLOSE (1), DATA (1), END (1), INPUT (1), LIST (1), LOAD (1)

**Operator mix:** `+` (7), `=` (18)

_Style notes: comment-heavy, well-documented style; text/UI-heavy programs (dense string literal usage)._

---

## Matan

**Programs (1):** Track 18 - Organizing the chaos

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 399 | -- |
| Total tokens | 4015 | -- |
| Distinct variable names | 49 | -- |
| REM comments / line | 0.128 | about average |
| GOSUB / line | 0.118 | 6.2x higher than average |
| POKE+PEEK+SYS / line | 0.138 | 6.2x higher than average |
| String literals / line | 0.511 | 1.7x higher than average |
| Variable refs / line | 2.008 | about average |
| Colon (multi-stmt lines) / line | 0.787 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (105), IF (77), THEN (77), GOTO (53), GOSUB (47), PRINT# (40), SYS (38), FOR (20), TO (20), GET# (19)

**Operator mix:** `*` (17), `+` (35), `-` (7), `=` (296)

_Style notes: heavy POKE/PEEK/SYS usage suggests a machine-language / hardware-level focus; makes heavy use of subroutines (GOSUB); text/UI-heavy programs (dense string literal usage)._

---

## Merk Ernst

**Programs (1):** Good aim with the C64

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 667 | -- |
| Total tokens | 4660 | -- |
| Distinct variable names | 321 | -- |
| REM comments / line | 0.153 | about average |
| GOSUB / line | 0.004 | 4.2x lower than average |
| POKE+PEEK+SYS / line | 0.001 | 14.8x lower than average |
| String literals / line | 0.390 | about average |
| Variable refs / line | 1.909 | about average |
| Colon (multi-stmt lines) / line | 0.538 | about average |
| Avg lexical error rate | 0.1% | -- |

**Top keywords used:** PRINT (151), PRINT# (47), NEXT (40), IF (13), RETURN (13), INPUT (7), INPUT# (6), GOTO (5), END (4), GET (4)

**Operator mix:** `*` (8), `+` (61), `-` (7), `/` (7), `=` (333), `^` (1)

_Style notes: metrics are close to the corpus average across the board._

---

## N. Mann

**Programs (3):** Copy with ease- Super Copy; MSE - Typing made safe and easy; SMON Part 3

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 352 | -- |
| Total tokens | 10835 | -- |
| Distinct variable names | 101 | -- |
| REM comments / line | 0.207 | 1.8x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.026 | 11.8x lower than average |
| Variable refs / line | 4.156 | 2.1x higher than average |
| Colon (multi-stmt lines) / line | 0.148 | 3.7x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (102), PRINT (9), NEXT (7), END (4), FOR (4), IF (4), DIM (2), STOP (2), THEN (2), TO (2)

**Operator mix:** `*` (3), `+` (14), `=` (42)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Norbert Haas

**Programs (2):** HiRes under control 1; HiRes under control 2

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 167 | -- |
| Total tokens | 1437 | -- |
| Distinct variable names | 18 | -- |
| REM comments / line | 0.198 | 1.7x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.102 | 4.6x higher than average |
| String literals / line | 0.126 | 2.4x lower than average |
| Variable refs / line | 0.479 | 4.1x lower than average |
| Colon (multi-stmt lines) / line | 0.383 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** DATA (35), PRINT (18), POKE (16), PRINT# (6), FOR (5), IF (5), INPUT (5), NEXT (5), THEN (5), TO (5)

**Operator mix:** `*` (2), `+` (8), `-` (1), `/` (2), `=` (14)

_Style notes: heavy POKE/PEEK/SYS usage suggests a machine-language / hardware-level focus; comment-heavy, well-documented style._

---

## O. Baake

**Programs (1):** Driving SImulator

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 160 | -- |
| Total tokens | 1801 | -- |
| Distinct variable names | 121 | -- |
| REM comments / line | 0.125 | about average |
| GOSUB / line | 0.006 | 3.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.331 | about average |
| Variable refs / line | 1.413 | about average |
| Colon (multi-stmt lines) / line | 0.444 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (35), NEXT (9), RETURN (5), END (1), GOSUB (1), GOTO (1), STOP (1)

**Operator mix:** `*` (9), `+` (2), `-` (5), `/` (1), `=` (49), `^` (6)

_Style notes: metrics are close to the corpus average across the board._

---

## Peter Falk

**Programs (3):** Top Class Terminal Program 1; Top Class Terminal Program 2; Top Class Terminal Program 3

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 882 | -- |
| Total tokens | 6713 | -- |
| Distinct variable names | 62 | -- |
| REM comments / line | 0.092 | about average |
| GOSUB / line | 0.059 | 3.1x higher than average |
| POKE+PEEK+SYS / line | 0.101 | 4.5x higher than average |
| String literals / line | 0.348 | about average |
| Variable refs / line | 1.291 | 1.5x lower than average |
| Colon (multi-stmt lines) / line | 0.375 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** IF (215), THEN (211), PRINT (164), POKE (82), GOSUB (52), GOTO (49), NEXT (46), FOR (39), TO (39), AND (38)

**Operator mix:** `*` (26), `+` (41), `-` (9), `/` (21), `=` (396)

_Style notes: heavy POKE/PEEK/SYS usage suggests a machine-language / hardware-level focus; makes heavy use of subroutines (GOSUB)._

---

## Peter Sprockhoff

**Programs (1):** Family Planning for VC20

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 161 | -- |
| Total tokens | 1265 | -- |
| Distinct variable names | 121 | -- |
| REM comments / line | 0.174 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.416 | about average |
| Variable refs / line | 2.273 | about average |
| Colon (multi-stmt lines) / line | 0.913 | 1.7x higher than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (29), RETURN (12), NEXT (5), INPUT# (3), PRINT# (3), STOP (3), END (2), RESTORE (2), INPUT (1), OR (1)

**Operator mix:** `*` (8), `+` (23), `-` (3), `/` (13), `=` (102)

_Style notes: compact style, packing multiple statements per line with ':'._

---

## Peter Zuser

**Programs (1):** Print list

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 38 | -- |
| Total tokens | 253 | -- |
| Distinct variable names | 31 | -- |
| REM comments / line | 0.263 | 2.2x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.211 | about average |
| Variable refs / line | 1.553 | about average |
| Colon (multi-stmt lines) / line | 0.579 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** NEXT (5), PRINT# (5), END (2), PRINT (2), DATA (1), INPUT (1), RESTORE (1)

**Operator mix:** `*` (3), `-` (1), `=` (17)

_Style notes: comment-heavy, well-documented style._

---

## Ralf Gutjahr

**Programs (1):** Crown No1

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 416 | -- |
| Total tokens | 6221 | -- |
| Distinct variable names | 413 | -- |
| REM comments / line | 0.144 | about average |
| GOSUB / line | 0.002 | 7.9x lower than average |
| POKE+PEEK+SYS / line | 0.002 | 9.2x lower than average |
| String literals / line | 0.300 | about average |
| Variable refs / line | 2.805 | about average |
| Colon (multi-stmt lines) / line | 1.202 | 2.2x higher than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** RETURN (35), PRINT (31), NEXT (26), DATA (3), GOTO (2), GOSUB (1), INPUT (1), POKE (1)

**Operator mix:** `*` (6), `+` (27), `/` (7), `=` (381)

_Style notes: compact style, packing multiple statements per line with ':'._

---

## Ralph Babel

**Programs (1):** From screen to cassette floppy disk

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 18 | -- |
| Total tokens | 574 | -- |
| Distinct variable names | 27 | -- |
| REM comments / line | 0.056 | 2.1x lower than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.222 | about average |
| Variable refs / line | 2.889 | about average |
| Colon (multi-stmt lines) / line | 1.167 | 2.1x higher than average |
| Avg lexical error rate | 0.2% | -- |

**Top keywords used:** PRINT (3), CLR (2), NEXT (2), END (1), RETURN (1)

**Operator mix:** `*` (4), `+` (3), `-` (1), `/` (2), `=` (12)

_Style notes: sparsely commented code; compact style, packing multiple statements per line with ':'._

---

## Robert Treichler

**Programs (1):** VIC - The intelligent program

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 283 | -- |
| Total tokens | 2356 | -- |
| Distinct variable names | 394 | -- |
| REM comments / line | 0.219 | 1.9x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.353 | about average |
| Variable refs / line | 2.922 | about average |
| Colon (multi-stmt lines) / line | 0.410 | about average |
| Avg lexical error rate | 2.0% | -- |

**Top keywords used:** DATA (79), ? (23), PRINT (10), NEXT (7), TO (6), RETURN (5), NOT (3), END (2), FOR (2), AND (1)

**Operator mix:** `*` (3), `+` (14), `-` (8), `/` (1), `=` (128)

_Style notes: comment-heavy, well-documented style._

---

## Spitzner

**Programs (1):** Disk designer

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 249 | -- |
| Total tokens | 1502 | -- |
| Distinct variable names | 60 | -- |
| REM comments / line | 0.068 | 1.7x lower than average |
| GOSUB / line | 0.044 | 2.3x higher than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.402 | about average |
| Variable refs / line | 1.325 | about average |
| Colon (multi-stmt lines) / line | 0.422 | about average |
| Avg lexical error rate | 3.1% | -- |

**Top keywords used:** PRINT (52), IF (27), THEN (25), AND (12), FOR (11), GOSUB (11), GOTO (11), TO (11), NEXT (10), PRINT# (7)

**Operator mix:** `*` (25), `+` (10), `-` (24), `=` (106)

_Style notes: makes heavy use of subroutines (GOSUB)._

---

## Thomas Strigl

**Programs (1):** Samurai Strategy game

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 481 | -- |
| Total tokens | 3313 | -- |
| Distinct variable names | 239 | -- |
| REM comments / line | 0.069 | 1.7x lower than average |
| GOSUB / line | 0.002 | 9.2x lower than average |
| POKE+PEEK+SYS / line | 0.004 | 5.3x lower than average |
| String literals / line | 0.206 | about average |
| Variable refs / line | 1.975 | about average |
| Colon (multi-stmt lines) / line | 0.464 | about average |
| Avg lexical error rate | 0.6% | -- |

**Top keywords used:** PRINT (80), NEXT (17), INPUT (8), RETURN (8), TO (5), GOTO (2), POKE (2), STEP (2), AND (1), DIM (1)

**Operator mix:** `*` (25), `+` (25), `-` (11), `/` (8), `=` (281)

_Style notes: metrics are close to the corpus average across the board._

---

## Ulrich Grothaus

**Programs (1):** Worktool

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 124 | -- |
| Total tokens | 1251 | -- |
| Distinct variable names | 102 | -- |
| REM comments / line | 0.161 | about average |
| GOSUB / line | 0.016 | about average |
| POKE+PEEK+SYS / line | 0.008 | 2.8x lower than average |
| String literals / line | 0.210 | about average |
| Variable refs / line | 2.702 | about average |
| Colon (multi-stmt lines) / line | 0.685 | about average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (22), NEXT (7), INPUT (4), END (3), GOSUB (2), RETURN (2), TO (2), DEF (1), POKE (1), RESTORE (1)

**Operator mix:** `*` (8), `+` (9), `-` (1), `/` (2), `=` (24)

_Style notes: metrics are close to the corpus average across the board._

---

## Uv Gaisberg

**Programs (1):** List and deletion protection made easy

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 28 | -- |
| Total tokens | 733 | -- |
| Distinct variable names | 23 | -- |
| REM comments / line | 0.250 | 2.1x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.071 | 4.2x lower than average |
| Variable refs / line | 1.000 | 2.0x lower than average |
| Colon (multi-stmt lines) / line | 0.179 | 3.1x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** END (2), PRINT (2), IF (1), NEXT (1), THEN (1)

**Operator mix:** `+` (2), `=` (2)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Uwe Klatt

**Programs (1):** RAM floppy

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 56 | -- |
| Total tokens | 525 | -- |
| Distinct variable names | 24 | -- |
| REM comments / line | 0.464 | 4.0x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.107 | 2.8x lower than average |
| Variable refs / line | 0.875 | 2.2x lower than average |
| Colon (multi-stmt lines) / line | 0.250 | 2.2x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (6), NEXT (3), NEW (1)

**Operator mix:** `+` (3), `=` (6)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Uwe Repplinger

**Programs (1):** Floppy disk magic

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 41 | -- |
| Total tokens | 266 | -- |
| Distinct variable names | 24 | -- |
| REM comments / line | 0.171 | about average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.683 | 2.3x higher than average |
| Variable refs / line | 1.024 | 1.9x lower than average |
| Colon (multi-stmt lines) / line | 0.293 | 1.9x lower than average |
| Avg lexical error rate | 0.4% | -- |

**Top keywords used:** PRINT# (9), INPUT (5), PRINT (5), END (2), GET# (2)

**Operator mix:** `+` (2), `=` (8)

_Style notes: text/UI-heavy programs (dense string literal usage)._

---

## Uwe Schoenewolf

**Programs (3):** Hypra-Load times four 1; Hypra-Load times four 2; Hypra-Load times four 3

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 264 | -- |
| Total tokens | 3874 | -- |
| Distinct variable names | 86 | -- |
| REM comments / line | 0.193 | 1.6x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.193 | 1.6x lower than average |
| Variable refs / line | 1.277 | 1.5x lower than average |
| Colon (multi-stmt lines) / line | 0.235 | 2.3x lower than average |
| Avg lexical error rate | 0.4% | -- |

**Top keywords used:** PRINT (20), PRINT# (20), NEXT (6), GET# (5), CLR (2), INPUT# (2), RETURN (2), DATA (1), END (1), INPUT (1)

**Operator mix:** `*` (4), `+` (16), `-` (3), `=` (66)

_Style notes: comment-heavy, well-documented style; prefers one statement per line._

---

## Uwe Weiss

**Programs (1):** Playing in the third dimension

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 312 | -- |
| Total tokens | 3280 | -- |
| Distinct variable names | 214 | -- |
| REM comments / line | 0.064 | 1.8x lower than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.128 | 2.4x lower than average |
| Variable refs / line | 3.760 | 1.9x higher than average |
| Colon (multi-stmt lines) / line | 0.821 | 1.5x higher than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** NEXT (30), PRINT (20), RETURN (13), TI (3)

**Operator mix:** `*` (28), `+` (56), `-` (40), `/` (18), `=` (362)

_Style notes: compact style, packing multiple statements per line with ':'._

---

## Volker Buehn

**Programs (1):** Character editor

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 175 | -- |
| Total tokens | 1558 | -- |
| Distinct variable names | 142 | -- |
| REM comments / line | 0.229 | 2.0x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.326 | about average |
| Variable refs / line | 2.726 | about average |
| Colon (multi-stmt lines) / line | 0.857 | 1.6x higher than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (39), NEXT (10), RETURN (10), INPUT# (3), END (1), PRINT# (1), RESTORE (1)

**Operator mix:** `*` (5), `+` (12), `-` (2), `/` (2), `=` (102), `^` (5)

_Style notes: comment-heavy, well-documented style; compact style, packing multiple statements per line with ':'._

---

## Volker Muecke

**Programs (3):** Various tips and tricks for the C64 1; Various tips and tricks for the C64 2; Various tips and tricks for the C64 3

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 92 | -- |
| Total tokens | 697 | -- |
| Distinct variable names | 47 | -- |
| REM comments / line | 0.065 | 1.8x lower than average |
| GOSUB / line | 0.087 | 4.6x higher than average |
| POKE+PEEK+SYS / line | 0.065 | 2.9x higher than average |
| String literals / line | 0.272 | about average |
| Variable refs / line | 1.935 | about average |
| Colon (multi-stmt lines) / line | 1.054 | 1.9x higher than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (19), FOR (10), TO (10), NEXT (9), GOSUB (8), POKE (6), RETURN (6), STEP (6), DATA (5), GOTO (2)

**Operator mix:** `=` (70)

_Style notes: heavy POKE/PEEK/SYS usage suggests a machine-language / hardware-level focus; makes heavy use of subroutines (GOSUB); compact style, packing multiple statements per line with ':'._

---

## W. Hopf

**Programs (1):** The C64 as a pet

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 32 | -- |
| Total tokens | 284 | -- |
| Distinct variable names | 34 | -- |
| REM comments / line | 0.250 | 2.1x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.125 | 2.4x lower than average |
| Variable refs / line | 1.219 | 1.6x lower than average |
| Colon (multi-stmt lines) / line | 0.469 | about average |
| Avg lexical error rate | 0.4% | -- |

**Top keywords used:** PRINT (4), NEXT (2), NEW (1), SAVE (1)

**Operator mix:** `+` (1), `=` (3)

_Style notes: comment-heavy, well-documented style._

---

## Wolf-d.robrahn

**Programs (1):** VC20 controls Super 8 camera

| Metric | Value | vs corpus avg |
|---|---:|---|
| Total statement lines | 94 | -- |
| Total tokens | 422 | -- |
| Distinct variable names | 32 | -- |
| REM comments / line | 0.287 | 2.5x higher than average |
| GOSUB / line | 0.000 | 100.0x lower than average |
| POKE+PEEK+SYS / line | 0.000 | 100.0x lower than average |
| String literals / line | 0.511 | 1.7x higher than average |
| Variable refs / line | 0.926 | 2.1x lower than average |
| Colon (multi-stmt lines) / line | 0.138 | 3.9x lower than average |
| Avg lexical error rate | 0.0% | -- |

**Top keywords used:** PRINT (34), NEXT (5), INPUT (3), RETURN (1)

**Operator mix:** `*` (1), `+` (1), `/` (2), `=` (18)

_Style notes: comment-heavy, well-documented style; text/UI-heavy programs (dense string literal usage); prefers one statement per line._

---

