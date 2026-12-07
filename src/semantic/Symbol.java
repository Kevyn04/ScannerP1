package semantic;

import java.util.ArrayList;
import java.util.List;

//one row of the symbol table = one name
//a name can be declared in more than one scope (for ex. a global x and an x inside an if block),
//so every declaration of the name is kept as a Binding, in the order they were declared.
//this matches the table from class: x -> scope 0 holds 10, block 1 holds 5
/**
 * @author Kevyn Victor Salonga
 * @author Ryan Stencavage
 * @author Domenic Doyle
 */

public class Symbol {

    //what kind of name it is, goes in the Attributes column
    public static final String VARIABLE = "variable";
    public static final String LOOP_VARIABLE = "loop variable";
    public static final String FUNCTION = "function";

    public static class Binding {
        public final String type;       //int, float, bool, mat, cmplx
        public final String kind;       //variable, loop variable, function
        public final int level;         //scope level: 0 = global, 1 = inside one block, 2 = block inside a block, etc
        public final int block;         //which block it was declared in, 0 = global (printed as "-")
        public final int line;          //source line of the declaration, 0 for built-ins
        public final String value;      //initial value as written in the source, null if it was never given one
        public final int rows;          //matrix size, -1 if not a matrix or the size isnt known at compile time
        public final int cols;
        public final String extra;      //anything else for the Attributes column

        //true once the variable has a value
        //the semantic analyzer uses this for the uninitialized identifier check
        public boolean initialized;

        public Binding(String type, String kind, int level, int block, int line,
                       String value, int rows, int cols, String extra) {
            this.type = type;
            this.kind = kind;
            this.level = level;
            this.block = block;
            this.line = line;
            this.value = value;
            this.rows = rows;
            this.cols = cols;
            this.extra = extra;
            this.initialized = value != null;
        }

        public boolean isMatrix() {
            return type.equals("mat");
        }

        public boolean sizeKnown() {
            return rows >= 0 && cols >= 0;
        }

        //text for Attributes column for ex. "variable, size=2x2"
        public String attributes() {
            StringBuilder sb = new StringBuilder(kind);
            if (isMatrix() && kind.equals(VARIABLE)) {
                sb.append(", size=");
                sb.append(sizeKnown() ? rows + "x" + cols : "unknown");
            }
            if (extra != null) sb.append(", ").append(extra);
            return sb.toString();
        }

        //text for Scope column for ex. "0:[10]", built-in functions have no value so just "0"
        public String scopeCell() {
            if (kind.equals(FUNCTION)) return String.valueOf(level);
            return level + ":[" + (value == null ? "uninit" : value) + "]";
        }

        //text for Block column, global has no block so it shows as "-"
        public String blockCell() {
            return block == 0 ? "-" : String.valueOf(block);
        }
    }

    public final String name;
    public final List<Binding> bindings = new ArrayList<>();
    public Symbol(String name) {
        this.name = name;
    }

    //the declaration of this name in a given block.
    //null if it wasn't declared there
    public Binding inBlock(int block) {
        for (Binding b : bindings) {
            if (b.block == block) return b;
        }
        return null;
    }

    public boolean isFunction() {
        return !bindings.isEmpty() && bindings.get(0).kind.equals(FUNCTION);
    }
}