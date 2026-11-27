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

    private static final String[] RULES = {
            //program and statement list
            "P -> SL EOF",
            "SL -> ST SL | ε",
            "ST -> DECL | ASGNST | IFST | WST | FST | FUNCST",
            "DECL -> IDEC | FDEC | BDEC | MDEC | CDEC",

            //assignment
            //CHANGED from our submitted CFG: The old ASGNST had four alternatives that all began
            //with "id =" so one token could not choose between them.
            //Now ASGNST reads "id =" once, and the new nonterminal ASGNRHS
            //(assignment right-hand side) chooses using the token after "=": an expression,
            //a matrix function (trans/inv/rand), or true/false.
            "ASGNST -> ID ASSIGN ASGNRHS",
            "ASGNRHS -> EXPR | MEXPRFUNC | TRUE | FALSE",

            //int
            "IDEC -> INT ID IINIT",
            "IINIT -> ASSIGN EXPR | ε",

            //float
            "FDEC -> FLOAT ID FINIT",
            "FINIT -> ASSIGN EXPR | ε",

            //bool
            //CHANGED from submitted CFG: The old BINIT had two alternatives that both began
            //with "=". Now BINIT reads "=" once, and the new nonterminal BVAL (bool value)
            //chooses between true and false.
            "BDEC -> BOOL ID BINIT",
            "BINIT -> ASSIGN BVAL | ε",
            "BVAL -> TRUE | FALSE",

            //matrix
            // CHANGED from the original CFG (three spots):
            //1. MINIT: the old alternatives both began with "=". Now MINIT
            //reads "=" once and the NEW nonterminal MRHS (matrix right-hand side) chooses
            //between a matrix literal and a matrix expression.
            //2. ROWS: the old ROWS had two alternatives that both began with
            //a ROW. Now ROWS reads one ROW, and the new nonterminal ROWST (rows tail) decides
            //whether a "," and more rows follow, or if the list ends (ε).
            //3. ROW: the old ROW  had the same problem but with MATNUM. Now ROW reads one
            //MATNUM, and the NEW nonterminal ROWX (rest of row) decides whether more numbers
            //follow or the row ends (ε).
            "MDEC -> MAT ID MINIT",
            "MINIT -> ASSIGN MRHS | ε",
            "MRHS -> LBRACKET ROWS RBRACKET | MEXPR",
            "ROWS -> ROW ROWST",
            "ROWST -> COMMA ROWS | ε",
            "ROW -> MATNUM ROWX",
            "ROWX -> ROW | ε",
            "MATNUM -> NUM | MINUS NUM",

            //complex
            "CDEC -> CMPLX ID CINIT",
            "CINIT -> ASSIGN LPAREN NUM COMMA NUM RPAREN | ε",

            //control statements
            "IFST -> IF LPAREN COND RPAREN LBRACE SL RBRACE ELSEST",
            "ELSEST -> ELSE LBRACE SL RBRACE | ε",
            "WST -> WHILE LPAREN COND RPAREN LBRACE SL RBRACE",
            "FST -> FOR LPAREN ID ASSIGN EXPR RANGE EXPR RPAREN LBRACE SL RBRACE",

            //condition
            //CHANGED from the original CFG. The old COND  had two alternatives that could both begin
            //with "id", since an expression can start with an id.
            //Now COND reads an EXPR first, and the new nonterminal CONDT (condition tail) decides
            //whether a comparison such as "< 3" follows. With ε, a bare variable like if (flag)
            //still works. For example, "if (3 + 4)"  now passes the parser.
            //rejecting it would be a semantic check, not a syntax check.
            "COND -> EXPR CONDT | TRUE | FALSE",
            "CONDT -> ROP EXPR | ε",
            "ROP -> LT | LE | GT | GE | EQ | NEQ",

            //expressions
            "EXPR -> TR TL",
            "TL -> AOP TR TL | ε",
            "TR -> FC FL",
            "FL -> MOP FC FL | ε",
            "FC -> LPAREN EXPR RPAREN | ID | NUM | FUNC | MINUS FC",
            "AOP -> PLUS | MINUS",
            "MOP -> STAR | SLASH",

            //built-in functions
            "FUNC -> LEN LPAREN MEXPR RPAREN | DET LPAREN MEXPR RPAREN | SQRT LPAREN EXPR RPAREN",

            //CHANGED from the submitted CFG: MEXPR used to list trans/inv/rand, which
            //duplicated MEXPRFUNC. Now they are defined once, in MEXPRFUNC Same language.
            "MEXPR -> ID | MEXPRFUNC",
            "FUNCST -> FUNC | MEXPRFUNC",
            "MEXPRFUNC -> TRANS LPAREN MEXPR RPAREN | INV LPAREN MEXPR RPAREN | RAND LPAREN EXPR COMMA EXPR RPAREN",
    };

    private final List<Production> productions = new ArrayList<>();
    private final Set<String> nonterminals = new LinkedHashSet<>();

    //turns the text rules above into Production objects
    public Grammar() {
        for (String rule : RULES) {
            String[] sides = rule.split("->");
            String lhs = sides[0].trim();
            nonterminals.add(lhs);
            for (String alternative : sides[1].split("\\|")) {
                alternative = alternative.trim();
                List<String> rhs = new ArrayList<>();
                if (!alternative.equals("ε")) {
                    rhs.addAll(Arrays.asList(alternative.split("\\s+")));
                }
                productions.add(new Production(lhs, rhs));
            }
        }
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
