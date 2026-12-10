package semantic;

import parser.Node;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SemanticAnalyzer {
    private final SymbolTable symbolTable;
    private final List<SemanticError> errors = new ArrayList<>();
    private final Set<Symbol.Binding> declared = new HashSet<>(); // keeps track of declarations
    private final Set<Symbol.Binding> initialized = new HashSet<>(); // keeps track of initialized variables

    public SemanticAnalyzer(SymbolTable symbolTable) {
        this.symbolTable = symbolTable;
    }

    // run semantic checks and return any errors
    public List<SemanticError> analyze(Node root) {
        errors.clear();
        declared.clear();
        initialized.clear();

        checkRedeclarations();
        visit(root);

        return errors;
    }

    // record redeclarations found by the symbol table
    private void checkRedeclarations() {
        for (SymbolTable.Redeclaration r : symbolTable.getRedeclarations()) {
            errors.add(new SemanticError(r.line,r.name + " was already declared in this scope on line " + r.firstLine));
        }
    }

    private Symbol.Binding resolve(Node id) {
        Symbol symbol = symbolTable.get(id.lexeme);

        // look for the variable in accessible scopes
        if (symbol != null) {
            for (int block : id.openBlocks) {
                Symbol.Binding binding = symbol.inBlock(block);

                if (binding != null && declared.contains(binding)) {
                    return binding;
                }
            }

            // check if the variable exists outside the current scope
            for (Symbol.Binding binding : symbol.bindings) {
                if (declared.contains(binding)) {
                    errors.add(new SemanticError(id.line, id.lexeme + " is outside its valid scope"));
                    return null;
                }
            }
        }

        errors.add(new SemanticError(id.line, id.lexeme + " was used before being declared"));

        return null;
    }

    // check if a variable can be used
    private void checkIdentifier(Node id) {
        Symbol.Binding binding = resolve(id);

        if (binding != null && !initialized.contains(binding)) {
            errors.add(new SemanticError(id.line, id.lexeme + " has not been initialized"));
        }
    }

    // handle variable declarations
    private void checkDeclaration(Node node) {
        Node id = node.children.get(1);
        Node init = node.children.get(2);

        if (id.decl != null) {
            declared.add(id.decl);
        }

        visit(init);

        if (id.decl != null && !init.children.isEmpty() && init.children.get(0).label.equals("ASSIGN")) {
            initialized.add(id.decl);
        }
    }

    // handle assignments to existing variables
    private void checkAssignment(Node node) {
        Node id = node.children.get(0);
        Symbol.Binding binding = resolve(id);

        // check the right side before initializing the variable
        visit(node.children.get(2));

        if (binding != null) {
            initialized.add(binding);
        }
    }

    // check the range and initialize the loop variable
    private void checkForLoop(Node node) {
        Node id = node.children.get(2);

        visit(node.children.get(4));
        visit(node.children.get(6));

        Set<Symbol.Binding> before = new HashSet<>(initialized);

        if (id.decl != null) {
            declared.add(id.decl);
            initialized.add(id.decl);
        }

        // check statements inside the loop
        for (int i = 8; i < node.children.size(); i++) {
            visit(node.children.get(i));
        }

        // the loop may never run
        initialized.clear();
        initialized.addAll(before);
    }

    // recursively check nodes in the parse tree
    private void visit(Node node) {
        switch (node.label) {
            case "IDEC":
            case "FDEC":
            case "BDEC":
            case "MDEC":
            case "CDEC":
                checkDeclaration(node);
                break;

            case "ASGNST":
                checkAssignment(node);
                break;

            case "IFST":
                checkIf(node);
                break;

            case "WST":
                checkWhile(node);
                break;

            case "FST":
                checkForLoop(node);
                break;

            case "ID":
                checkIdentifier(node);
                break;

            default:
                for (Node child : node.children) {
                    visit(child);
                }
                break;
        }
    }

    // check initialization in both branches
    private void checkIf(Node node) {
        visit(node.children.get(2));

        Set<Symbol.Binding> before = new HashSet<>(initialized);

        // check the if block
        visit(node.children.get(5));
        Set<Symbol.Binding> ifInitialized = new HashSet<>(initialized);

        // reset before checking the else block
        initialized.clear();
        initialized.addAll(before);

        visit(node.children.get(7));

        // keep variables initialized in both branches
        initialized.retainAll(ifInitialized);
    }

    // check statements inside the while loop
    private void checkWhile(Node node) {
        visit(node.children.get(2));

        Set<Symbol.Binding> before = new HashSet<>(initialized);

        visit(node.children.get(5));

        // the loop may never run
        initialized.clear();
        initialized.addAll(before);
    }
}