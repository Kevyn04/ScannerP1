package parser;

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
    public final List<Node> children = new ArrayList<>();

    //for non-terminal nodes
    public Node(String label) {
        this(label, null);
    }

    //Makes a node with text for token leaves for ex. new Node("ID", "x").
    public Node(String label, String lexeme) {
        this.label = label;
        this.lexeme = lexeme;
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

    //indented text version of the tree that goes in the message area
    //0 is starting depth representing we are at root
    public String toTreeString() {
        StringBuilder sb = new StringBuilder();
        build(sb, 0);
        return sb.toString();
    }

    //Writes this node's label (plus its text if it's a token), indented two spaces per level of depth.
    //then it recursively calls itself on each child one level deeper
    private void build(StringBuilder sb, int depth) {
        sb.append("  ".repeat(depth)).append(label);
        if (lexeme != null) sb.append("  '").append(lexeme).append("'");
        sb.append('\n');
        for (Node child : children) child.build(sb, depth + 1);
    }
}