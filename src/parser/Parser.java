package parser;

import lexer.Token;
import semantic.Symbol;
import semantic.SymbolTable;

import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

public class Parser {
    private final List<Token> tokens;
    private final Grammar grammar;
    private final ParseTable parseTable;
    private int position;
    //Project 4: filled in while parsing by the action symbols (#decl, #enter, #exit, #forvar)
    private SymbolTable symbolTable = new SymbolTable();

    // initializes parser with tokens generated from the scanner
    public Parser(List<Token> tokens) {
        this.tokens = tokens;
        this.grammar = new Grammar();
        this.parseTable = new ParseTable(grammar);
        this.position = 0;
    }

    // stores a grammar symbol and its parent in the parse tree
    private static class StackEntry {
        String symbol;
        Node parent;

        StackEntry(String symbol, Node parent) {
            this.symbol = symbol;
            this.parent = parent;
        }
    }

    //the symbol table built by the last parse() call
    public SymbolTable getSymbolTable() {
        return symbolTable;
    }

    // validates the token sequence and creates a parse tree
    public Node parse() {
        position = 0;
        symbolTable = new SymbolTable();

        Stack<StackEntry> stack = new Stack<>();
        Node root = new Node(Grammar.START);

        stack.push(new StackEntry(Grammar.START, null));

        // process grammar symbols until the stack is empty
        while (!stack.isEmpty()) {
            StackEntry entry = stack.pop();
            String symbol = entry.symbol;

            //action symbol: run its code, it doesnt match a token so position stays the same
            //they also dont go in the parse tree
            if (Grammar.isAction(symbol)) {
                runAction(symbol, entry.parent);
                continue;
            }

            Token currToken = tokens.get(position);
            String tokenType = currToken.type.name();

            if (grammar.isNonterminal(symbol)){
                // select a production using the current token as lookahead
                Grammar.Production production = parseTable.getProduction(symbol, tokenType);
                if(production == null) throw new ParseException(currToken);

                Node node;

                // reuse the existing root or attach a new node to its parent
                if (entry.parent == null) {
                    node = root;
                } else {
                    node = new Node(symbol);
                    entry.parent.add(node);
                }

                if (production.rhs.isEmpty()) {
                    node.add(Node.epsilon());
                } else {
                    // push symbols in reverse order so they are processed left to right
                    for (int i = production.rhs.size() - 1; i >= 0 ; i--) {
                        StackEntry stackEntry = new StackEntry(production.rhs.get(i), node);
                        stack.push(stackEntry);
                    }
                }
            } else {
                if (!symbol.equals(tokenType)) throw new ParseException(currToken, symbol);
                Node leaf = new Node(symbol, currToken.lexeme, currToken.line);
                //remember where this id was and which blocks were open, the semantic analyzer needs it
                if (symbol.equals("ID")) {
                    leaf.openBlocks = symbolTable.openBlocks();
                    leaf.position = position;
                }
                entry.parent.add(leaf);
                position++;
            }
        }

        // check for any unprocessed tokens
        if (position != tokens.size()) throw new ParseException(tokens.get(position), "end of input");

        return root;
    }

    // ---------------- action symbols ----------------

    //node = the node of the production the action is in (IDEC, FST, ...)
    //everything to the left of the action is already parsed into node's children
    private void runAction(String action, Node node) {
        switch (action) {
            case "#enter":
                symbolTable.enterScope();
                break;
            case "#exit":
                symbolTable.exitScope();
                break;
            case "#decl":
                declare(node);
                break;
            case "#forvar":
                declareLoopVar(node);
                break;
            default:
                throw new IllegalStateException("unknown action symbol " + action);
        }
    }

    //#decl, node is IDEC/FDEC/BDEC/MDEC/CDEC: children are  type keyword, ID, init (IINIT, MINIT...)
    private void declare(Node node) {
        String type = node.children.get(0).lexeme; //"int", "mat", ...
        Node id = node.children.get(1);
        Node init = node.children.get(2);

        //no "= ..." part means the init is just ε
        String value = null;
        if (!init.children.get(0).label.equals(ParseTable.EPS)) {
            //skip the "=" and turn the rest back into text, for ex. "10" or "[1 2, 3 4]"
            value = text(init.children.subList(1, init.children.size()));
        }

        int rows = -1, cols = -1;
        if (type.equals("mat") && value != null) {
            int[] size = matrixSize(init.children.get(1)); //the MRHS node
            rows = size[0];
            cols = size[1];
        }

        id.decl = symbolTable.declare(id.lexeme, type, Symbol.VARIABLE, id.line, value, rows, cols);
    }

    //#forvar, node is FST: FOR ( ID = EXPR .. EXPR ) { ...
    //the loop variable is an int and it always has a value, so the value is the range
    private void declareLoopVar(Node node) {
        Node id = node.children.get(2);
        String value = text(node.children.get(4)) + ".." + text(node.children.get(6));
        id.decl = symbolTable.declare(id.lexeme, "int", Symbol.LOOP_VARIABLE, id.line, value, -1, -1);
    }

    // ---------------- matrix sizes ----------------
    //{rows, cols}, or {-1, -1} if we cant know it at compile time

    //MRHS -> [ ROWS ]  or  MEXPR
    private int[] matrixSize(Node mrhs) {
        Node first = mrhs.children.get(0);
        if (first.label.equals("LBRACKET")) return literalSize(mrhs.children.get(1));
        return mexprSize(first);
    }

    //ROWS -> ROW ROWST,  ROWST -> , ROWS | ε,  ROW -> MATNUM ROWX,  ROWX -> ROW | ε
    //count the rows, and the numbers in each row. if the rows arent all the same length
    //the size doesnt make sense so its unknown
    private int[] literalSize(Node rowsNode) {
        int rows = 0;
        int cols = -1;
        Node r = rowsNode;
        while (r != null) {
            int count = 0;
            Node row = r.children.get(0);
            while (row != null) {
                count++;
                Node rowx = row.children.get(1);
                row = rowx.children.get(0).label.equals("ROW") ? rowx.children.get(0) : null;
            }
            if (cols == -1) cols = count;
            else if (cols != count) return new int[]{-1, -1};
            rows++;

            Node rowst = r.children.get(1);
            r = rowst.children.get(0).label.equals("COMMA") ? rowst.children.get(1) : null;
        }
        return new int[]{rows, cols};
    }

    //MEXPR -> ID  or  MEXPRFUNC
    private int[] mexprSize(Node mexpr) {
        Node first = mexpr.children.get(0);
        if (first.label.equals("ID")) {
            //copying another matrix, use its size if we know it
            Symbol.Binding b = symbolTable.lookup(first.lexeme);
            if (b != null && b.isMatrix()) return new int[]{b.rows, b.cols};
            return new int[]{-1, -1};
        }
        return funcSize(first);
    }

    //MEXPRFUNC -> trans ( MEXPR ) | inv ( MEXPR ) | rand ( EXPR , EXPR )
    private int[] funcSize(Node func) {
        String name = func.children.get(0).label;
        if (name.equals("TRANS")) {
            int[] s = mexprSize(func.children.get(2));
            return new int[]{s[1], s[0]}; //transpose swaps rows and cols
        }
        if (name.equals("INV")) {
            return mexprSize(func.children.get(2)); //inverse is the same size
        }
        //rand(rows, cols), only known if both are plain numbers like rand(2,9)
        return new int[]{intLiteral(func.children.get(2)), intLiteral(func.children.get(4))};
    }

    //the int value of an EXPR if its just a whole number like 3, otherwise -1
    private int intLiteral(Node expr) {
        List<Node> leaves = new ArrayList<>();
        leaves(expr, leaves);
        if (leaves.size() != 1 || !leaves.get(0).label.equals("NUM")) return -1;
        try {
            int n = Integer.parseInt(leaves.get(0).lexeme);
            return n >= 0 ? n : -1;
        } catch (NumberFormatException e) {
            return -1; //a float like 2.5
        }
    }

    // ---------------- helpers ----------------

    //all the token leaves under a node in order (skips ε)
    private void leaves(Node node, List<Node> out) {
        if (node.lexeme != null) {
            out.add(node);
            return;
        }
        for (Node child : node.children) leaves(child, out);
    }

    private String text(Node node) {
        List<Node> one = new ArrayList<>();
        one.add(node);
        return text(one);
    }

    //turns parsed nodes back into source text for the symbol table, for ex. "rand(2, 9)" or "x + 1"
    //puts a space between tokens except around brackets/parens and before commas
    private String text(List<Node> nodes) {
        List<Node> toks = new ArrayList<>();
        for (Node n : nodes) leaves(n, toks);

        StringBuilder sb = new StringBuilder();
        String prev = null;
        for (Node t : toks) {
            String l = t.label;
            boolean noSpace = prev == null
                    || prev.equals("LPAREN") || prev.equals("LBRACKET")
                    || l.equals("RPAREN") || l.equals("RBRACKET") || l.equals("COMMA")
                    //no space in a call like sqrt(x) or an index like a[3]
                    || ((l.equals("LPAREN") || l.equals("LBRACKET")) && !isOperator(prev));
            if (!noSpace) sb.append(' ');
            sb.append(t.lexeme);
            prev = l;
        }
        return sb.toString();
    }

    private boolean isOperator(String label) {
        switch (label) {
            case "PLUS": case "MINUS": case "STAR": case "SLASH": case "ASSIGN": case "COMMA":
            case "LT": case "LE": case "GT": case "GE": case "EQ": case "NEQ": case "RANGE":
                return true;
            default:
                return false;
        }
    }
}
