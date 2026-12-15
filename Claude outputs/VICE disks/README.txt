64'er games for VICE (x64sc)
============================

Games 1.d64 and Games 2.d64 hold the 23 programs in "BASIC Programs/Games",
tokenised from the repaired listings with petcat (VICE 3.7.1). The 23 games
need about 800 blocks, and one 1541 disk holds 664, so they are on two disks.
The prg folder has the same programs as single files.

How to start
------------
1. Start x64sc and drag "Games 1.d64" (or Games 2) onto the window. VICE
   autostarts the first file, a menu.
   (Or File > Attach disk image > Drive 8, then type  LOAD"MENU",8  and  RUN.)
2. Type the game's number and press RETURN. The menu types the LOAD and RUN
   commands for you.
3. To see the disk contents:  LOAD"$",8  then  LIST.

By hand:  LOAD"SPACE INVADERS",8  then  RUN.


Games that need something extra
-------------------------------
Crown No. 1 (disk 1)
   BASIC must start at 16384 before loading, as the listing's first line
   says. The menu does this for you. By hand:
     POKE44,64:POKE16384,0:NEW
     LOAD"CROWN NO1",8
     RUN

Chess for the C64 (disk 1)
   Load and run "CHESS LOADER". It puts the machine routines in memory and
   then loads "CHESS" (the main program) by itself.

PAC-BOY (disk 2)
   "PAC-BOY" loads its machine-code part "MA-PAC" from the disk by itself.
   MA-PAC is already on the disk. It was built from the DATA in "PAC-BOY DATA"
   exactly as that program writes it, and the listing's own check
   (5939 values, checksum 676734) matches. You only need "PAC-BOY DATA" if
   MA-PAC is deleted.

Invaders (disk 1)
   Written in Simons' Basic (PROC/EXEC), so it needs the Simons' Basic
   cartridge. Attach it with File > Attach cartridge image (you need your own
   cartridge image), reset, then load the menu again. Invaders keeps its
   high-score table in a file "TAB INVADERS" on the disk, so leave the disk
   writable.

Racer without a helmet (disk 2, "RACER (VIC-20)")
   The 64'er page says it runs only on an unexpanded VC 20 (VIC-20). It will
   not work in x64sc. Open Games 2.d64 in xvic (VICE's VIC-20) with no memory
   expansion, then type  LOAD"RACER (VIC-20)",8  and  RUN.
   Lines 110, 980 and 1040 say POKE3679 as printed in the magazine (line 20
   has POKE36879). On an unexpanded VIC-20 there is no RAM at 3679, so these
   POKEs do nothing. The listing was left as printed.


Known limitation: screen layout
-------------------------------
The machine translation of the 64'er listings also collapsed runs of spaces
inside strings to one space. For example, Brain training line 220 was
"{rvon}   {left}..." on the page and "{rvon} {left}..." in the corpus. This
was checked and restored only where a line was compared with the page.
Elsewhere the programs run, but some screens may be narrower or less centred
than the originals. It affects the translated games, not Q-Bernd, The
Pharaoh's Tomb or The search for the 6510 (German originals).


File names on the disks
-----------------------
Disk 1                 listing in BASIC Programs/Games
  menu                 (the menu)
  apocalypse now       Apocalypse Now.txt
  blockbusters         Competition Screen page Top programs on one screen - Blockbusters.txt
  brain training       Brain training with Supermemory.txt
  chess loader         Chess for the C64 - machine routines.txt
  chess                Chess for the C64 - main program.txt
  chessmaster          Chessmaster expands.txt
  crown no1            Crown No1.txt
  driving sim          Driving SImulator.txt
  emergency land       Emergency Landing.txt
  ancient rome         Fight like in Ancient Rome.txt
  hot wheels           Hot Wheels.txt
  invaders             Invaders.txt   (tokenised with Simons' Basic keywords)
  mastermind           Mastermind as a 4-line poem.txt
  naval warfare        Naval warfare by telephone.txt

Disk 2
  menu                 (the menu)
  pac-boy              PAC-BOY.txt
  pac-boy data         PAC-BOY_data.txt
  ma-pac               (written from PAC-BOY_data.txt's DATA, loads at $3000)
  pharaoh's tomb       The Pharaoh's Tomb.txt
  3d connect four      Playing in the third dimension.txt
  q-bernd              Q-Bernd.txt
  racer (vic-20)       Race without a helmet.txt   (load address $1001)
  samurai              Samurai Strategy game.txt
  space invaders       Space Invaders.txt
  search for 6510      The search for the processor.txt


How they were checked
---------------------
Every program was read back from the disk images and listed back with
petcat. All 23 match their listings line for line, apart from spacing and
code aliases such as {green}/{grn}. The repairs made to the listings first
are logged in Claude outputs/Control code repairs/control_code_repairs.csv,
and the files as they were before the repairs are in "Before repair".
The games could not be run here: the Linux build of VICE has no C64 ROMs.
