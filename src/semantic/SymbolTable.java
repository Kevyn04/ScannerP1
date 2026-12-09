package semantic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

//the program's symbol table (ST). the parser fills it while it parses
//semantic analyzer reads it afterwards to find errors
//scopes work like a stack where the global scope (level 0) is always at the bottom
//every { } block of an if / else / while / for pushes a new scope and pops it at the }
//each block gets its own number in the order they appear (1, 2, 3, etc)
/**
 * @author Kevyn Victor Salonga
 * @author Ryan Stencavage
 * @author Domenic Doyle
 */
public class SymbolTable {

    //one open scope on the stack
    private static class Scope {
        final int level;
        final int block;

        Scope(int level, int block) {
            this.level = level;
            this.block = block;
        }
    }

    //a name declared twice in the same scope
    //parser finds these while it builds the table, semantic analyzer reports them
    public static class Redeclaration {
        public final String name;
        public final String type;       //type used in second declaration
        public final int line;          //line of second declaration
        public final int firstLine;     //line of declaration that was already there

        Redeclaration(String name, String type, int line, int firstLine) {
            this.name = name;
            this.type = type;
            this.line = line;
            this.firstLine = firstLine;
        }
    }

    //LinkedHashMap keeps the names in the order they were first declared
    private final Map<String, Symbol> symbols = new LinkedHashMap<>();
    private final Deque<Scope> scopes = new ArrayDeque<>();
    private final List<Redeclaration> redeclarations = new ArrayList<>();
    private int blockCount = 0;

    public SymbolTable() {
        scopes.push(new Scope(0, 0));
        addBuiltins();
    }

    //MatrixLang's built-in functions are names too so they go in the table as functions
    //they are global and can't be redeclared since their names are keywords in the scanner
    private void addBuiltins() {
        builtin("det", "float", "params: (mat)");
        builtin("len", "int", "params: (mat)");
        builtin("sqrt", "float", "params: (number)");
        builtin("trans", "mat", "params: (mat)");
        builtin("inv", "mat", "params: (mat)");
        builtin("rand", "mat", "params: (rows, cols)");
    }

    private void builtin(String name, String returnType, String params) {
        Symbol s = new Symbol(name);
        s.bindings.add(new Symbol.Binding(returnType, Symbol.FUNCTION, 0, 0, 0, null, -1, -1,
                "built-in, " + params));
        symbols.put(name, s);
    }

    //scopes ----------

    //called at the { of a block
    public void enterScope() {
        blockCount++;
        scopes.push(new Scope(currentLevel() + 1, blockCount));
    }

    //called at the } of a block
    public void exitScope() {
        if (scopes.size() > 1) scopes.pop();
    }

    public int currentLevel() {
        return scopes.peek().level;
    }

    public int currentBlock() {
        return scopes.peek().block;
    }

    //the blocks that are open right now, innermost first
    //name is visible if it was declared in one of these
    public List<Integer> openBlocks() {
        List<Integer> result = new ArrayList<>();
        for (Scope s : scopes) result.add(s.block);
        return result;
    }

    // ---------------- declaring and looking up ----------------

    //adds a declaration in current scope
    //if name is already declared in this same scope it is a redeclaration
    //it gets recorded and first declaration is kept, returning null in that case
    //the same name in a different scope is fine it just shadows the outer one
    public Symbol.Binding declare(String name, String type, String kind, int line,
                                  String value, int rows, int cols) {
        Symbol symbol = symbols.computeIfAbsent(name, Symbol::new);

        Symbol.Binding existing = symbol.inBlock(currentBlock());
        if (existing != null) {
            redeclarations.add(new Redeclaration(name, type, line, existing.line));
            return null;
        }

        Symbol.Binding b = new Symbol.Binding(type, kind, currentLevel(), currentBlock(), line,
                value, rows, cols, null);
        symbol.bindings.add(b);
        return b;
    }

    //finds the declaration of a name that is visible from the scopes open right now
    //the innermost one wins, null if name isn't visible
    public Symbol.Binding lookup(String name) {
        return lookup(name, openBlocks());
    }

    //same thing but from a list of open blocks
    //so the semantic analyzer can do lookups after the parser is done
    public Symbol.Binding lookup(String name, List<Integer> openBlocks) {
        Symbol symbol = symbols.get(name);
        if (symbol == null) return null;
        for (int block : openBlocks) {
            Symbol.Binding b = symbol.inBlock(block);
            if (b != null) return b;
        }
        return null;
    }

    //the whole row for a name, null if it was never declared anywhere
    public Symbol get(String name) {
        return symbols.get(name);
    }

    public Collection<Symbol> getSymbols() {
        return symbols.values();
    }

    public List<Redeclaration> getRedeclarations() {
        return redeclarations;
    }

    //printing ----------------

    //table that goes in the GUI's message area.
    //one row per name, a name declared in more than one scope shows every declaration in
    //the Scope and Block columns, for ex. x -> Scope "0:[10]  1:[5]", Block "-, 1"
    @Override
    public String toString() {
        String[] header = {"Name", "Type", "Scope", "Block", "Attributes"};
        List<String[]> rows = new ArrayList<>();

        //variables first in the order they were declared, then the built-in functions
        for (Symbol s : symbols.values()) {
            if (!s.isFunction() && !s.bindings.isEmpty()) rows.add(row(s));
        }
        for (Symbol s : symbols.values()) {
            if (s.isFunction()) rows.add(row(s));
        }

        //each column as wide as its longest entry
        int[] width = new int[header.length];
        for (int i = 0; i < header.length; i++) width[i] = header[i].length();
        for (String[] r : rows) {
            for (int i = 0; i < r.length; i++) width[i] = Math.max(width[i], r[i].length());
        }

        StringBuilder sb = new StringBuilder();
        appendRow(sb, header, width);
        int total = 0;
        for (int w : width) total += w + 3; //each column plus its " | "
        total -= 3;
        sb.append("-".repeat(total)).append('\n');
        for (String[] r : rows) appendRow(sb, r, width);
        return sb.toString();
    }

    private String[] row(Symbol s) {
        List<String> types = new ArrayList<>();
        List<String> scopes = new ArrayList<>();
        List<String> blocks = new ArrayList<>();
        List<String> attributes = new ArrayList<>();
        for (Symbol.Binding b : s.bindings) {
            types.add(b.type);
            scopes.add(b.scopeCell());
            blocks.add(b.blockCell());
            attributes.add(b.attributes());
        }
        return new String[]{
                s.name,
                joinIfDifferent(types, ", "),
                String.join("  ", scopes),
                String.join(", ", blocks),
                joinIfDifferent(attributes, " | ")
        };
    }

    //if every declaration has the same type/attributes just show it once,
    //otherwise list them in the same order as the Scope column
    private String joinIfDifferent(List<String> values, String separator) {
        Set<String> distinct = new LinkedHashSet<>(values);
        if (distinct.size() == 1) return values.get(0);
        return String.join(separator, values);
    }

    private void appendRow(StringBuilder sb, String[] cells, int[] width) {
        for (int i = 0; i < cells.length; i++) {
            if (i == cells.length - 1) sb.append(cells[i]);
            else sb.append(String.format("%-" + width[i] + "s | ", cells[i]));
        }
        sb.append('\n');
    }
}