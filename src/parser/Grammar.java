package parser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/*
 * This is our submitted CFG stored as data so the parser can read it.
 * It is the list of productions, each one a list of symbols
 * It is left-factored so it is LL(1).
 */

public class Grammar {

    public static final String START = "P";

    //action symbols (Project 4). they start with # and are not tokens or nonterminals:
    //when the parser pops one it runs code to build the symbol table instead of matching a token
    //#decl   = end of a declaration, add the name to the symbol table
    //#enter  = a { block starts, open a new scope
    //#exit   = the block's } was read, close the scope
    //#forvar = add a for loop's variable to the loop's scope
    //the parse table skips them when it works out FIRST/FOLLOW
    public static boolean isAction(String symbol) {
        return symbol.startsWith("#");
    }

    //one production, for ex.  SL -> ST SL   (an empty rhs means ε)
    public static class Production {
        public final String lhs;
        public final List<String> rhs;

        public Production(String lhs, List<String> rhs) {
            this.lhs = lhs;
            this.rhs = rhs;
        }

        @Override
        public String toString() {
            return lhs + " -> " + (rhs.isEmpty() ? "ε" : String.join(" ", rhs));
        }
    }

    private final List<Production> productions = new ArrayList<>();
    private final Set<String> nonterminals = new LinkedHashSet<>();

    //adds one production: the left side, then the symbols of the right side (no symbols = ε)
    private void add(String lhs, String... rhs) {
        nonterminals.add(lhs);
        productions.add(new Production(lhs, Arrays.asList(rhs)));
    }

    //our productions
    public Grammar() {
        //program and statement list
        add("P", "SL", "EOF");
        add("SL", "ST", "SL");
        add("SL");
        add("ST", "DECL");
        add("ST", "ASGNST");
        add("ST", "IFST");
        add("ST", "WST");
        add("ST", "FST");
        add("ST", "FUNCST");
        add("DECL", "IDEC");
        add("DECL", "FDEC");
        add("DECL", "BDEC");
        add("DECL", "MDEC");
        add("DECL", "CDEC");

        //assignment
        //CHANGED from our submitted CFG: The old ASGNST had four alternatives that all began
        //with "id =" so one token could not choose between them.
        //Now ASGNST reads "id =" once, and the new nonterminal ASGNRHS
        //(assignment right-hand side) chooses using the token after "=": an expression,
        //a matrix function (trans/inv/rand), or true/false.
        add("ASGNST", "ID", "ASSIGN", "ASGNRHS");
        add("ASGNRHS", "EXPR");
        add("ASGNRHS", "MEXPRFUNC");
        add("ASGNRHS", "LBRACKET", "ROWS", "RBRACKET");
        add("ASGNRHS", "TRUE");
        add("ASGNRHS", "FALSE");

        //int
        //#decl goes at the end so the type, name and value are already parsed when we add it to the ST
        add("IDEC", "INT", "ID", "IINIT", "#decl");
        add("IINIT", "ASSIGN", "EXPR");
        add("IINIT");

        //float
        add("FDEC", "FLOAT", "ID", "FINIT", "#decl");
        add("FINIT", "ASSIGN", "EXPR");
        add("FINIT");

        //bool
        //CHANGED from submitted CFG: The old BINIT had two alternatives that both began
        //with "=". Now BINIT reads "=" once, and the new nonterminal BVAL (bool value)
        //chooses between true and false.
        add("BDEC", "BOOL", "ID", "BINIT", "#decl");
        add("BINIT", "ASSIGN", "BVAL");
        add("BINIT");
        add("BVAL", "TRUE");
        add("BVAL", "FALSE");

        //matrix
        //CHANGED from the original CFG (three spots):
        //1. MINIT: the old alternatives both began with "=". Now MINIT
        //reads "=" once and the NEW nonterminal MRHS (matrix right-hand side) chooses
        //between a matrix literal and a matrix expression.
        //2. ROWS: the old ROWS had two alternatives that both began with
        //a ROW. Now ROWS reads one ROW, and the new nonterminal ROWST (rows tail) decides
        //whether a "," and more rows follow, or if the list ends (ε).
        //3. ROW: the old ROW  had the same problem but with MATNUM. Now ROW reads one
        //MATNUM, and the NEW nonterminal ROWX (rest of row) decides whether more numbers
        //follow or the row ends (ε).
        add("MDEC", "MAT", "ID", "MINIT", "#decl");
        add("MINIT", "ASSIGN", "MRHS");
        add("MINIT");
        add("MRHS", "LBRACKET", "ROWS", "RBRACKET");
        add("MRHS", "MEXPR");
        add("ROWS", "ROW", "ROWST");
        add("ROWST", "COMMA", "ROWS");
        add("ROWST");
        add("ROW", "MATNUM", "ROWX");
        add("ROWX", "ROW");
        add("ROWX");
        add("MATNUM", "NUM");
        add("MATNUM", "MINUS", "NUM");

        //complex
        add("CDEC", "CMPLX", "ID", "CINIT", "#decl");
        add("CINIT", "ASSIGN", "LPAREN", "NUM", "COMMA", "NUM", "RPAREN");
        add("CINIT");

        //control statements
        //CHANGED for Project 4: added #enter after every { and #exit after every } for the scopes
        //for loop also has #forvar so the loop variable goes in the loops scope not the outer one
        add("IFST", "IF", "LPAREN", "COND", "RPAREN", "LBRACE", "#enter", "SL", "RBRACE", "#exit", "ELSEST");
        add("ELSEST", "ELSE", "LBRACE", "#enter", "SL", "RBRACE", "#exit");
        add("ELSEST");
        add("WST", "WHILE", "LPAREN", "COND", "RPAREN", "LBRACE", "#enter", "SL", "RBRACE", "#exit");
        add("FST", "FOR", "LPAREN", "ID", "ASSIGN", "EXPR", "RANGE", "EXPR", "RPAREN",
                "LBRACE", "#enter", "#forvar", "SL", "RBRACE", "#exit");

        //condition
        //CHANGED from the original CFG. The old COND  had two alternatives that could both begin
        //with "id", since an expression can start with an id.
        //Now COND reads an EXPR first, and the new nonterminal CONDT (condition tail) decides
        //whether a comparison such as "< 3" follows. With ε, a bare variable like if (flag)
        //still works. For example, "if (3 + 4)"  now passes the parser.
        //rejecting it would be a semantic check, not a syntax check.
        add("COND", "EXPR", "CONDT");
        add("COND", "TRUE");
        add("COND", "FALSE");
        add("CONDT", "ROP", "EXPR");
        add("CONDT");
        add("ROP", "LT");
        add("ROP", "LE");
        add("ROP", "GT");
        add("ROP", "GE");
        add("ROP", "EQ");
        add("ROP", "NEQ");

        //expressions
        add("EXPR", "TR", "TL");
        add("TL", "AOP", "TR", "TL");
        add("TL");
        add("TR", "FC", "FL");
        add("FL", "MOP", "FC", "FL");
        add("FL");
        add("FC", "LPAREN", "EXPR", "RPAREN");
        //CHANGED for Project 4: an id in an expression can now be indexed for ex. a[3] or a[1, 2]
        //this is needed so the semantic analyzer can check array indices at compile time
        //IDX (index) is ε for a plain variable, IDXT (index tail) allows a second index for row, col.
        add("FC", "ID", "IDX");
        add("FC", "NUM");
        add("FC", "FUNC");
        add("FC", "MINUS", "FC");
        add("IDX", "LBRACKET", "EXPR", "IDXT", "RBRACKET");
        add("IDX");
        add("IDXT", "COMMA", "EXPR");
        add("IDXT");
        add("AOP", "PLUS");
        add("AOP", "MINUS");
        add("MOP", "STAR");
        add("MOP", "SLASH");

        //built-in functions
        add("FUNC", "LEN", "LPAREN", "MEXPR", "RPAREN");
        add("FUNC", "DET", "LPAREN", "MEXPR", "RPAREN");
        add("FUNC", "SQRT", "LPAREN", "EXPR", "RPAREN");

        //CHANGED from the submitted CFG: MEXPR used to list trans/inv/rand, which
        //duplicated MEXPRFUNC. Now they are defined once in MEXPRFUNC.
        add("MEXPR", "ID");
        add("MEXPR", "MEXPRFUNC");
        add("FUNCST", "FUNC");
        add("FUNCST", "MEXPRFUNC");
        add("MEXPRFUNC", "TRANS", "LPAREN", "MEXPR", "RPAREN");
        add("MEXPRFUNC", "INV", "LPAREN", "MEXPR", "RPAREN");
        add("MEXPRFUNC", "RAND", "LPAREN", "EXPR", "COMMA", "EXPR", "RPAREN");
    }

    public List<Production> getProductions() {
        return productions;
    }
    //a symbol is a nonterminal when it appears on the left side of a rule
    public boolean isNonterminal(String symbol) {
        return nonterminals.contains(symbol);
    }
    public Set<String> getNonterminals() {
        return nonterminals;
    }
}