package parser;

import lexer.Token;

import java.util.List;
import java.util.Stack;

public class Parser {
    private final List<Token> tokens;
    private final Grammar grammar;
    private final ParseTable parseTable;
    private int position;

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

    // validates the token sequence and creates a parse tree
    public Node parse() {
        position = 0;

        Stack<StackEntry> stack = new Stack<>();
        Node root = new Node(Grammar.START);

        stack.push(new StackEntry(Grammar.START, null));

        // process grammar symbols until the stack is empty
        while (!stack.isEmpty()) {
            StackEntry entry = stack.pop();
            String symbol = entry.symbol;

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
                entry.parent.add(new Node(symbol, currToken.lexeme, currToken.line));
                position++;
            }
        }

        // check for any unprocessed tokens
        if (position != tokens.size()) throw new ParseException(tokens.get(position), "end of input");

        return root;
    }
}