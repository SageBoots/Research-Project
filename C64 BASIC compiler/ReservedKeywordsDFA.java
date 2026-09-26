import java.util.HashMap;
import java.util.Map;

public class ReservedKeywordsDFA implements TokenRecognizer
{
    private State currentState;
    private final Map<State, Map<Character, State>> transitionTable;
    private final Map<State, String> acceptingStates;

    @Override
    public String recognize(String input, int startIndex)
    {
        reset();
        int index = startIndex;

        while (index < input.length())
        {
            char c = Character.toLowerCase(input.charAt(index));
            Map<Character, ReservedKeywordsDFA.State> transitions = transitionTable.get(currentState);

            if (transitions != null && transitions.containsKey(c))
            {
                currentState = transitions.get(c);
                ++index;
            }
            else
            {
                break;
            }
        }

        if (acceptingStates.containsKey(currentState))
        {
            return input.substring(startIndex, index);
        }
        else
        {
            return null; // No token recognized
        }
    }

    @Override
    public String getTokenClass()
    {
        return "reserved_keyword";
    }

    private enum State
    {
        START,
        A, AB, ABS,
           AN, AND,
           AS, ASC,
           AT, ATN,
        C, CH, CHR, CHR_DOLLAR,
           CL, CLO, CLOS, CLOSE,
               CLR,
           CM, CMD,
           CO, CON, CONT,
               COS,
        D, DA, DAT, DATA,
           DE, DEF,
           DI, DIM,
        E, EN, END,
           EX, EXP,
        F, FN,
           FO, FOR,
           FR, FRE,
        G, GE, GET, GET_HASH,
           GO, GOS, GOSU, GOSUB,
               GOT, GOTO,
        I, IF,
           IN, INP, INPU, INPUT, INPUT_HASH,
               INT,
        L, LE, LEF, LEFT, LEFT_DOLLAR,
               LEN,
               LET,
           LI, LIS, LIST,
           LO, LOA, LOAD,
               LOG,
        M, MI, MID, MID_DOLLAR,
        N, NE, NEW,
               NEX, NEXT,
           NO, NOT,
        O, ON,
           OP, OPE, OPEN,
           OR,
        P, PE, PEE, PEEK,
           PI,
           PO, POK, POKE,
               POS,
           PR, PRI, PRIN, PRINT, PRINT_HASH,
        R, RE, REA, READ,
               REM,
               RES, REST, RESTO, RESTOR, RESTORE,
               RET, RETU, RETUR, RETURN,
           RI, RIG, RIGH, RIGHT, RIGHT_DOLLAR,
           RN, RND,
           RU, RUN,
        S, SA, SAV, SAVE,
           SG, SGN,
           SI, SIN,
           SP, SPC,
           SQ, SQR,
           ST, STA, STAT, STATU, STATUS,
               STE, STEP,
               STO, STOP,
               STR, STR_DOLLAR,
           SY, SYS,
        T, TA, TAB,
               TAN,
           TH, THE, THEN,
           TI, TIM, TIME, TIME_DOLLAR,
               TI_DOLLAR,
           TO,
        U, US, USR,
        V, VA, VAL,
           VE, VER, VERI, VERIF, VERIFY,
        W, WA, WAI, WAIT
    }

    public ReservedKeywordsDFA()
    {
        currentState = State.START;
        transitionTable = new HashMap<>();
        acceptingStates = new HashMap<>();

        initializeTransitionTable();
        initializeAcceptingStates();
    }

    private void initializeTransitionTable()
    {
        for (State state : State.values())
        {
            transitionTable.put(state, new HashMap<>());
        }

        // --- A ---
        transitionTable.get(State.START).put('a', State.A);
        // --- ABS ---
        transitionTable.get(State.A).put('b', State.AB);
        transitionTable.get(State.AB).put('s', State.ABS);
        // --- AND ---
        transitionTable.get(State.A).put('n', State.AN);
        transitionTable.get(State.AN).put('d', State.AND);
        // --- ASC ---
        transitionTable.get(State.A).put('s', State.AS);
        transitionTable.get(State.AS).put('c', State.ASC);
        // --- ATN ---
        transitionTable.get(State.A).put('t', State.AT);
        transitionTable.get(State.AT).put('n', State.ATN);

        // --- C ---
        transitionTable.get(State.START).put('c', State.C);
        // --- CHR and CHR_DOLLAR ---
        transitionTable.get(State.C).put('h', State.CH);
        transitionTable.get(State.CH).put('r', State.CHR);
        transitionTable.get(State.CHR).put('$', State.CHR_DOLLAR);
        // --- CLOSE ---
        transitionTable.get(State.C).put('l', State.CL);
        transitionTable.get(State.CL).put('o', State.CLO);
        transitionTable.get(State.CLO).put('s', State.CLOS);
        transitionTable.get(State.CLOS).put('e', State.CLOSE);
        // --- CLR ---
        transitionTable.get(State.CL).put('r', State.CLR);
        // --- CMD ---
        transitionTable.get(State.C).put('m', State.CM);
        transitionTable.get(State.CM).put('d', State.CMD);
        // --- CONT ---
        transitionTable.get(State.C).put('o', State.CO);
        transitionTable.get(State.CO).put('n', State.CON);
        transitionTable.get(State.CON).put('t', State.CONT);
        // --- COS ---
        transitionTable.get(State.CO).put('s', State.COS);

        // --- D ---
        transitionTable.get(State.START).put('d', State.D);
        // --- DATA ---
        transitionTable.get(State.D).put('a', State.DA);
        transitionTable.get(State.DA).put('t', State.DAT);
        transitionTable.get(State.DAT).put('a', State.DATA);
        // --- DEF ---
        transitionTable.get(State.D).put('e', State.DE);
        transitionTable.get(State.DE).put('f', State.DEF);
        // --- DIM ---
        transitionTable.get(State.D).put('i', State.DI);
        transitionTable.get(State.DI).put('m', State.DIM);

        // --- E ---
        transitionTable.get(State.START).put('e', State.E);
        // --- END ---
        transitionTable.get(State.E).put('n', State.EN);
        transitionTable.get(State.EN).put('d', State.END);
        // --- EXP ---
        transitionTable.get(State.E).put('x', State.EX);
        transitionTable.get(State.EX).put('p', State.EXP);

        // --- F ---
        transitionTable.get(State.START).put('f', State.F);
        // --- FN ---
        transitionTable.get(State.F).put('n', State.FN);
        // --- FOR ---
        transitionTable.get(State.F).put('o', State.FO);
        transitionTable.get(State.FO).put('r', State.FOR);
        // --- FRE ---
        transitionTable.get(State.F).put('r', State.FR);
        transitionTable.get(State.FR).put('e', State.FRE);

        // --- G ---
        transitionTable.get(State.START).put('g', State.G);
        // --- GET and GET_HASH ---
        transitionTable.get(State.G).put('e', State.GE);
        transitionTable.get(State.GE).put('t', State.GET);
        transitionTable.get(State.GET).put('#', State.GET_HASH);
        // --- GOSUB ---
        transitionTable.get(State.G).put('o', State.GO);
        transitionTable.get(State.GO).put('s', State.GOS);
        transitionTable.get(State.GOS).put('u', State.GOSU);
        transitionTable.get(State.GOSU).put('b', State.GOSUB);
        // --- GOTO ---
        transitionTable.get(State.GO).put('t', State.GOT);
        transitionTable.get(State.GOT).put('o', State.GOTO);

        // --- I ---
        transitionTable.get(State.START).put('i', State.I);
        // --- IF ---
        transitionTable.get(State.I).put('f', State.IF);
        // --- INPUT and INPUT$ ---
        transitionTable.get(State.I).put('n', State.IN);
        transitionTable.get(State.IN).put('p', State.INP);
        transitionTable.get(State.INP).put('u', State.INPU);
        transitionTable.get(State.INPU).put('t', State.INPUT);
        transitionTable.get(State.INPUT).put('#', State.INPUT_HASH);
        // --- INT ---
        transitionTable.get(State.IN).put('t', State.INT);

        // --- L ---
        transitionTable.get(State.START).put('l', State.L);
        // --- LEFT and LEFT$ ---
        transitionTable.get(State.L).put('e', State.LE);
        transitionTable.get(State.LE).put('f', State.LEF);
        transitionTable.get(State.LEF).put('t', State.LEFT);
        transitionTable.get(State.LEFT).put('$', State.LEFT_DOLLAR);
        // --- LEN ---
        transitionTable.get(State.LE).put('n', State.LEN);
        // --- LET ---
        transitionTable.get(State.LE).put('t', State.LET);
        // --- LIST ---
        transitionTable.get(State.L).put('i', State.LI);
        transitionTable.get(State.LI).put('s', State.LIS);
        transitionTable.get(State.LIS).put('t', State.LIST);
        // --- LOAD ---
        transitionTable.get(State.L).put('o', State.LO);
        transitionTable.get(State.LO).put('a', State.LOA);
        transitionTable.get(State.LOA).put('d', State.LOAD);
        // --- LOG ---
        transitionTable.get(State.LO).put('g', State.LOG);

        // --- M ---
        transitionTable.get(State.START).put('m', State.M);
        // --- MID and MID$ ---
        transitionTable.get(State.M).put('i', State.MI);
        transitionTable.get(State.MI).put('d', State.MID);
        transitionTable.get(State.MID).put('$', State.MID_DOLLAR);

        // --- N ---
        transitionTable.get(State.START).put('n', State.N);
        // --- NEW ---
        transitionTable.get(State.N).put('e', State.NE);
        transitionTable.get(State.NE).put('w', State.NEW);
        // --- NEXT ---
        transitionTable.get(State.NE).put('x', State.NEX);
        transitionTable.get(State.NEX).put('t', State.NEXT);
        // --- NOT ---
        transitionTable.get(State.N).put('o', State.NO);
        transitionTable.get(State.NO).put('t', State.NOT);

        // --- O ---
        transitionTable.get(State.START).put('o', State.O);
        // --- ON ---
        transitionTable.get(State.O).put('n', State.ON);
        // --- OPEN ---
        transitionTable.get(State.O).put('p', State.OP);
        transitionTable.get(State.OP).put('e', State.OPE);
        transitionTable.get(State.OPE).put('n', State.OPEN);
        // --- OR ---
        transitionTable.get(State.O).put('r', State.OR);

        // --- P ---
        transitionTable.get(State.START).put('p', State.P);
        // --- PEEK ---
        transitionTable.get(State.P).put('e', State.PE);
        transitionTable.get(State.PE).put('e', State.PEE);
        transitionTable.get(State.PEE).put('k', State.PEEK);
        // --- PI (π) ---
        transitionTable.get(State.P).put('i', State.PI);
        // --- POKE ---
        transitionTable.get(State.P).put('o', State.PO);
        transitionTable.get(State.PO).put('k', State.POK);
        transitionTable.get(State.POK).put('e', State.POKE);
        // --- POS ---
        transitionTable.get(State.PO).put('s', State.POS);
        // --- PRINT and PRINT$ ---
        transitionTable.get(State.P).put('r', State.PR);
        transitionTable.get(State.PR).put('i', State.PRI);
        transitionTable.get(State.PRI).put('n', State.PRIN);
        transitionTable.get(State.PRIN).put('t', State.PRINT);
        transitionTable.get(State.PRINT).put('#', State.PRINT_HASH);
        // --- PRINT shorthand (?) ---
        transitionTable.get(State.START).put('?', State.PRINT);

        // --- Special π ---
        transitionTable.get(State.START).put('π', State.PI);

        // --- R ---
        transitionTable.get(State.START).put('r', State.R);
        // --- READ ---
        transitionTable.get(State.R).put('e', State.RE);
        transitionTable.get(State.RE).put('a', State.REA);
        transitionTable.get(State.REA).put('d', State.READ);
        // --- REM ---
        transitionTable.get(State.RE).put('m', State.REM);
        // --- RESTORE ---
        transitionTable.get(State.RE).put('s', State.RES);
        transitionTable.get(State.RES).put('t', State.REST);
        transitionTable.get(State.REST).put('o', State.RESTO);
        transitionTable.get(State.RESTO).put('r', State.RESTOR);
        transitionTable.get(State.RESTOR).put('e', State.RESTORE);
        // --- RETURN ---
        transitionTable.get(State.RE).put('t', State.RET);
        transitionTable.get(State.RET).put('u', State.RETU);
        transitionTable.get(State.RETU).put('r', State.RETUR);
        transitionTable.get(State.RETUR).put('n', State.RETURN);
        // --- RIGHT and RIGHT$ ---
        transitionTable.get(State.R).put('i', State.RI);
        transitionTable.get(State.RI).put('g', State.RIG);
        transitionTable.get(State.RIG).put('h', State.RIGH);
        transitionTable.get(State.RIGH).put('t', State.RIGHT);
        transitionTable.get(State.RIGHT).put('$', State.RIGHT_DOLLAR);
        // --- RND ---
        transitionTable.get(State.R).put('n', State.RN);
        transitionTable.get(State.RN).put('d', State.RND);
        // --- RUN ---
        transitionTable.get(State.R).put('u', State.RU);
        transitionTable.get(State.RU).put('n', State.RUN);

        // --- S ---
        transitionTable.get(State.START).put('s', State.S);
        /// --- SAVE ---
        transitionTable.get(State.S).put('a', State.SA);
        transitionTable.get(State.SA).put('v', State.SAV);
        transitionTable.get(State.SAV).put('e', State.SAVE);
        // --- SGN ---
        transitionTable.get(State.S).put('g', State.SG);
        transitionTable.get(State.SG).put('n', State.SGN);
        // --- SIN ---
        transitionTable.get(State.S).put('i', State.SI);
        transitionTable.get(State.SI).put('n', State.SIN);
        // --- SPC ---
        transitionTable.get(State.S).put('p', State.SP);
        transitionTable.get(State.SP).put('c', State.SPC);
        // --- SQR ---
        transitionTable.get(State.S).put('q', State.SQ);
        transitionTable.get(State.SQ).put('r', State.SQR);
        // --- STATUS ---
        transitionTable.get(State.S).put('t', State.ST);
        transitionTable.get(State.ST).put('a', State.STA);
        transitionTable.get(State.STA).put('t', State.STAT);
        transitionTable.get(State.STAT).put('u', State.STATU);
        transitionTable.get(State.STATU).put('s', State.STATUS);
        // --- STEP ---
        transitionTable.get(State.ST).put('e', State.STE);
        transitionTable.get(State.STE).put('p', State.STEP);
        // --- STOP ---
        transitionTable.get(State.ST).put('o', State.STO);
        transitionTable.get(State.STO).put('p', State.STOP);
        // --- STR and STR$ ---
        transitionTable.get(State.ST).put('r', State.STR);
        transitionTable.get(State.STR).put('$', State.STR_DOLLAR);
        // --- SYS ---
        transitionTable.get(State.S).put('y', State.SY);
        transitionTable.get(State.SY).put('s', State.SYS);

        // --- T ---
        transitionTable.get(State.START).put('t', State.T);
        // --- TAB ---
        transitionTable.get(State.T).put('a', State.TA);
        transitionTable.get(State.TA).put('b', State.TAB);
        // --- TAN ---
        transitionTable.get(State.TA).put('n', State.TAN);
        // --- THEN ---
        transitionTable.get(State.T).put('h', State.TH);
        transitionTable.get(State.TH).put('e', State.THE);
        transitionTable.get(State.THE).put('n', State.THEN);
        // --- TIME and TIME$ ---
        transitionTable.get(State.T).put('i', State.TI);
        transitionTable.get(State.TI).put('m', State.TIM);
        transitionTable.get(State.TIM).put('e', State.TIME);
        transitionTable.get(State.TIME).put('$', State.TIME_DOLLAR);
        // --- TI$ ---
        transitionTable.get(State.TI).put('$', State.TI_DOLLAR);
        // --- TO ---
        transitionTable.get(State.T).put('o', State.TO);

        // --- U ---
        transitionTable.get(State.START).put('u', State.U);
        // --- USR ---
        transitionTable.get(State.U).put('s', State.US);
        transitionTable.get(State.US).put('r', State.USR);

        // --- V ---
        transitionTable.get(State.START).put('v', State.V);
        // --- VAL ---
        transitionTable.get(State.V).put('a', State.VA);
        transitionTable.get(State.VA).put('l', State.VAL);
        // --- VERIFY ---
        transitionTable.get(State.V).put('e', State.VE);
        transitionTable.get(State.VE).put('r', State.VER);
        transitionTable.get(State.VER).put('i', State.VERI);
        transitionTable.get(State.VERI).put('f', State.VERIF);
        transitionTable.get(State.VERIF).put('y', State.VERIFY);

        // --- W ---
        transitionTable.get(State.START).put('w', State.W);
        // --- WAIT ---
        transitionTable.get(State.W).put('a', State.WA);
        transitionTable.get(State.WA).put('i', State.WAI);
        transitionTable.get(State.WAI).put('t', State.WAIT);
    }

    private void initializeAcceptingStates()
    {
        // --- A ---
        acceptingStates.put(State.ABS, "abs");
        acceptingStates.put(State.AND, "and");
        acceptingStates.put(State.ASC, "asc");
        acceptingStates.put(State.ATN, "atn");

        // --- C ---
        acceptingStates.put(State.CHR, "chr");
        acceptingStates.put(State.CHR_DOLLAR, "chr$");
        acceptingStates.put(State.CLOSE, "close");
        acceptingStates.put(State.CLR, "clr");
        acceptingStates.put(State.CMD, "cmd");
        acceptingStates.put(State.CONT, "cont");
        acceptingStates.put(State.COS, "cos");

        // --- D ---
        acceptingStates.put(State.DATA, "data");
        acceptingStates.put(State.DEF, "def");
        acceptingStates.put(State.DIM, "dim");

        // --- E ---
        acceptingStates.put(State.END, "end");
        acceptingStates.put(State.EXP, "exp");

        // --- F ---
        acceptingStates.put(State.FN, "fn");
        acceptingStates.put(State.FOR, "for");
        acceptingStates.put(State.FRE, "fre");

        // --- G ---
        acceptingStates.put(State.GET, "get");
        acceptingStates.put(State.GET_HASH, "get#");
        acceptingStates.put(State.GOSUB, "gosub");
        acceptingStates.put(State.GOTO, "goto");

        // --- I ---
        acceptingStates.put(State.IF, "if");
        acceptingStates.put(State.INPUT, "input");
        acceptingStates.put(State.INPUT_HASH, "input#");
        acceptingStates.put(State.INT, "int");

        // --- L ---
        acceptingStates.put(State.LEFT, "left");
        acceptingStates.put(State.LEFT_DOLLAR, "left$");
        acceptingStates.put(State.LEN, "len");
        acceptingStates.put(State.LET, "let");
        acceptingStates.put(State.LIST, "list");
        acceptingStates.put(State.LOAD, "load");
        acceptingStates.put(State.LOG, "log");

        // --- M ---
        acceptingStates.put(State.MID, "mid");
        acceptingStates.put(State.MID_DOLLAR, "mid$");

        // --- N ---
        acceptingStates.put(State.NEW, "new");
        acceptingStates.put(State.NEXT, "next");
        acceptingStates.put(State.NOT, "not");

        // --- O ---
        acceptingStates.put(State.ON, "on");
        acceptingStates.put(State.OPEN, "open");
        acceptingStates.put(State.OR, "or");

        // --- P ---
        acceptingStates.put(State.PEEK, "peek");
        acceptingStates.put(State.PI, "π");
        acceptingStates.put(State.POKE, "poke");
        acceptingStates.put(State.POS, "pos");
        acceptingStates.put(State.PRINT, "print");
        acceptingStates.put(State.PRINT_HASH, "print#");

        // --- R ---
        acceptingStates.put(State.READ, "read");
        acceptingStates.put(State.REM, "rem");
        acceptingStates.put(State.RESTORE, "restore");
        acceptingStates.put(State.RETURN, "return");
        acceptingStates.put(State.RIGHT, "right");
        acceptingStates.put(State.RIGHT_DOLLAR, "right$");
        acceptingStates.put(State.RND, "rnd");
        acceptingStates.put(State.RUN, "run");

        // --- S ---
        acceptingStates.put(State.SAVE, "save");
        acceptingStates.put(State.SGN, "sgn");
        acceptingStates.put(State.SPC, "spc");
        acceptingStates.put(State.SIN, "sin");
        acceptingStates.put(State.SQR, "sqr");
        acceptingStates.put(State.ST, "st");
        acceptingStates.put(State.STATUS, "status");
        acceptingStates.put(State.STEP, "step");
        acceptingStates.put(State.STOP, "stop");
        acceptingStates.put(State.STR, "str");
        acceptingStates.put(State.STR_DOLLAR, "str$");
        acceptingStates.put(State.SYS, "sys");

        // --- T ---
        acceptingStates.put(State.TAB, "tab");
        acceptingStates.put(State.TAN, "tan");
        acceptingStates.put(State.THEN, "then");
        acceptingStates.put(State.TI, "ti");
        acceptingStates.put(State.TIME, "time");
        acceptingStates.put(State.TIME_DOLLAR, "time$");
        acceptingStates.put(State.TI_DOLLAR, "ti$");
        acceptingStates.put(State.TO, "to");

        // --- U ---
        acceptingStates.put(State.USR, "usr");

        // --- V ---
        acceptingStates.put(State.VAL, "val");
        acceptingStates.put(State.VERIFY, "verify");

        // --- W ---
        acceptingStates.put(State.WAIT, "wait");
    }

    public void reset()
    {
        currentState = State.START;
    }

    public String identifyKeyword(String input)
    {
        reset();

        for (char c : input.toCharArray())
        {
            Map<Character, State> transitions = transitionTable.get(currentState);

            if (transitions != null && transitions.containsKey(c))
            {
                currentState = transitions.get(c);
            }
            else
            {
                return null;
            }
        }

        return acceptingStates.get(currentState);
    }
}