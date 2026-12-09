package parser;

import semantic.Symbol;

import java.util.ArrayList;
import java.util.List;

//a node of the parse tree
//non-terminals (P, SL, EXPR...) have children and no lexeme
//terminals (INT, ID...) are leaves and carry the lexeme text

public class Node {
    //Label is the grammar name ("EXPR", "ID"). Lexeme is the token's actual text ("x", "5"),
    //Lexeme text is null for non-terminals. they have no text of their own.
    public final String label;
    public final String lexeme;
    //source line of the token to be used by the semantic analyzer for error messages
    //-1 for non-terminals, use getLine() to get the line of the first token under them
    public final int line;
    public final List<Node> children = new ArrayList<>();

    //Project 4 stuff, the parser only fills these in on ID leaves (null / -1 everywhere else)
    //openBlocks = blocks that were open when the id was read, innermost first (for the scope check)
    //position = index of the token in the token list, so we can tell if a use comes before the declaration
    //decl = if this id is the name being declared, the symbol table entry it made
    //(null if its just a use, or if it was a redeclaration)
    public List<Integer> openBlocks;
    public int position = -1;
    public Symbol.Binding decl;

    //for non-terminal nodes
    public Node(String label) {
        this(label, null);
    }

    //Makes a node with text for token leaves for ex. new Node("ID", "x").
    public Node(String label, String lexeme) {
        this(label, lexeme, -1);
    }

    //Makes a token leaf that also remembers its source line for ex. new Node("ID", "x", 4)
    public Node(String label, String lexeme, int line) {
        this.label = label;
        this.lexeme = lexeme;
        this.line = line;
    }

    //line of this node. for a non-terminal it is the line of the first token under it
    //returns -1 if there are no tokens under it (only ε)
    public int getLine() {
        if (line != -1) return line;
        for (Node child : children) {
            int l = child.getLine();
            if (l != -1) return l;
        }
        return -1;
    }

    //empty production, nothing node
    public static Node epsilon() {
        return new Node("ε");
    }

    //Adds a child to this node and returns this node so calls can be chained
    public Node add(Node child) {
        children.add(child);
        return this;
    }

    // indented text version of the tree that goes in the message area
    // start at the root with no indentation or branch
    public String toTreeString() {
        StringBuilder sb = new StringBuilder();
        build(sb, "", "", true);
        return sb.toString();
    }

    //Writes this node's label (plus its text if it's a token), with indentation and a branch.
    //then it recursively calls itself on each child one level deeper
    private void build(StringBuilder sb, String prefix, String branch, boolean isLast) {
        sb.append(prefix).append(branch).append(label);
        if (lexeme != null) sb.append("  '").append(lexeme).append("'");
        sb.append('\n');

        String childPrefix = prefix;

        // keep vertical line going if the node has more siblings
        if (!branch.isEmpty()) {
            if (isLast) {
                childPrefix += "    ";
            } else {
                childPrefix += "│   ";
            }
        }

        for (int i = 0; i < children.size(); i++) {
            boolean lastChild = i == children.size() - 1;

            if (lastChild) {
                children.get(i).build(sb, childPrefix, "└── ", true);
            } else {
                children.get(i).build(sb, childPrefix, "├── ", false);
            }
        }
    }
}