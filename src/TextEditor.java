import lexer.Lexer;
import lexer.Token;
import parser.Parser;
import parser.Node;
import parser.ParseException;
//import semantic.SemanticAnalyzer;  UNCOMMENT ONCE SEMANTIC CLASSES ARE DONE
//import semantic.SemanticError;    UNCOMMENT ONCE SEMANTIC CLASSES ARE DONE
import javax.swing.*;
import javax.swing.event.UndoableEditEvent;
import javax.swing.event.UndoableEditListener;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;
import javax.swing.undo.UndoManager;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

// text editor part of the assignment - new/open/save, cut/copy/paste, undo/redo
// also has a Tools menu that runs the scanner from part 2 on whatever is typed in
/**
 * @author Kevyn Victor Salonga
 * @author Domenic Doyle
 * @author Ryan Stencavage
 */
public class TextEditor extends JFrame {

    private final JTextArea textArea = new JTextArea();
    //the parser's message area showing the parse tree or the syntax error
    private final JTextArea messageArea = new JTextArea();

    private final UndoManager undoManager = new UndoManager();
    private final JFileChooser fileChooser = new JFileChooser();

    private File currentFile = null;
    private boolean dirty = false;

    public TextEditor() {
        super("MatrixLang Text Editor - Untitled");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(900, 650);
        setLocationRelativeTo(null);

        textArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        textArea.setLineWrap(false);
        textArea.setMargin(new Insets(5,5,5,5));
        // uhh this has to be attached to the Document not the JTextArea itself,
        // spent like 20 min confused why undo wasnt working before i figured that out
        textArea.getDocument().addUndoableEditListener(new UndoableEditListener() {
            @Override
            public void undoableEditHappened(UndoableEditEvent e) {
                undoManager.addEdit(e.getEdit());
            }
        });
        // yeah i know this is 3 basically identical methods but DocumentListener
        // makes you implement all 3 even if they all just do the same thing here
        textArea.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { markDirty(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { markDirty(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { markDirty(); }
        });

        fileChooser.setFileFilter(new FileNameExtensionFilter("Text Files (*.txt)", "txt"));

        setJMenuBar(buildMenuBar());
        add(buildToolBar(), BorderLayout.NORTH);

        //this puts the editor on top and the parser's message area underneath
        messageArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        messageArea.setEditable(false);
        messageArea.setLineWrap(false); //will keep symbol table columns lined up
        messageArea.setMargin(new Insets(5,5,5,5));
        JScrollPane messageScroll = new JScrollPane(messageArea);
        messageScroll.setBorder(BorderFactory.createTitledBorder("Messages: Symbol Table and Semantic Errors"));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(textArea), messageScroll);
        split.setResizeWeight(0.65);
        add(split, BorderLayout.CENTER);



        // gotta override the close button too or it just closes without asking
        // about unsaved changes, DO_NOTHING_ON_CLOSE above + this combo is what does it
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (confirmDiscardUnsaved()) dispose();
            }
        });
    }

    // setting up the menu bar and toolbar

    private JMenuBar buildMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu fileMenu = new JMenu("File");
        fileMenu.add(menuItem("New", e -> newFile()));
        fileMenu.add(menuItem("Open...", e -> openFile()));
        fileMenu.add(menuItem("Save", e -> saveFile()));
        fileMenu.add(menuItem("Save As...", e -> saveFileAs()));
        fileMenu.addSeparator();
        fileMenu.add(menuItem("Exit", e -> { if (confirmDiscardUnsaved()) dispose(); }));

        JMenu editMenu = new JMenu("Edit");
        editMenu.add(menuItem("Undo", e -> undo()));
        editMenu.add(menuItem("Redo", e -> redo()));
        editMenu.addSeparator();
        editMenu.add(menuItem("Cut", e -> textArea.cut()));
        editMenu.add(menuItem("Copy", e -> textArea.copy()));
        editMenu.add(menuItem("Paste", e -> textArea.paste()));

        JMenu toolsMenu = new JMenu("Tools");
        toolsMenu.add(menuItem("Tokenize (MatrixLang Scanner)", e -> tokenizeCurrentText()));
        toolsMenu.add(menuItem("Parse (MatrixLang Parser)", e -> parseCurrentText()));
        toolsMenu.add(menuItem("Show Parse Tree", e -> showParseTree()));


        menuBar.add(fileMenu);
        menuBar.add(editMenu);
        menuBar.add(toolsMenu);
        return menuBar;
    }

    private JToolBar buildToolBar() {
        JToolBar toolBar = new JToolBar();
        toolBar.setFloatable(false);
        toolBar.add(toolButton("New", e -> newFile()));
        toolBar.add(toolButton("Open", e -> openFile()));
        toolBar.add(toolButton("Save", e -> saveFile()));
        toolBar.addSeparator();
        toolBar.add(toolButton("Cut", e -> textArea.cut()));
        toolBar.add(toolButton("Copy", e -> textArea.copy()));
        toolBar.add(toolButton("Paste", e -> textArea.paste()));
        toolBar.addSeparator();
        toolBar.add(toolButton("Undo", e -> undo()));
        toolBar.add(toolButton("Redo", e -> redo()));
        toolBar.addSeparator();
        toolBar.add(toolButton("Tokenize", e -> tokenizeCurrentText()));
        toolBar.add(toolButton("Parse", e -> parseCurrentText()));
        toolBar.add(toolButton("Parse Tree", e -> showParseTree()));
        return toolBar;
    }

    private JMenuItem menuItem(String label, java.awt.event.ActionListener action) {
        JMenuItem item = new JMenuItem(label);
        item.addActionListener(action);
        return item;
    }

    private JButton toolButton(String label, java.awt.event.ActionListener action) {
        JButton button = new JButton(label);
        button.addActionListener(action);
        return button;
    }

    // new / open / save

    private void newFile() {
        if (!confirmDiscardUnsaved()) return;
        setTitle("MatrixLang Text Editor - Untitled");
        textArea.setText("");
        undoManager.discardAllEdits();
        currentFile = null;
        setDirty(false);
    }

    private void openFile() {
        if (!confirmDiscardUnsaved()) return;
        if (fileChooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = fileChooser.getSelectedFile();
        try {
            String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
            textArea.setText(content);
            undoManager.discardAllEdits();
            currentFile = file;
            setDirty(false);
        } catch (IOException ex) {
            showError("Could not open file:\n" + ex.getMessage());
        }
    }

    private void saveFile() {
        if (currentFile == null) {
            saveFileAs();
            return;
        }
        writeToFile(currentFile);
    }

    private void saveFileAs() {
        if (fileChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;

        File file = fileChooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".txt")) {
            file = new File(file.getParentFile(), file.getName() + ".txt");
        }
        writeToFile(file);
    }

    private void writeToFile(File file) {
        try {
            Files.writeString(file.toPath(), textArea.getText(), StandardCharsets.UTF_8);
            currentFile = file;
            setDirty(false);
        } catch (IOException ex) {
            showError("Could not save file:\n" + ex.getMessage());
        }
    }
    // this for the buttons of
    // undo / redo

    private void undo() {
        try {
            if (undoManager.canUndo()) undoManager.undo();
        } catch (CannotUndoException ignored) {

        }
    }

    private void redo() {
        try {
            if (undoManager.canRedo()) undoManager.redo();
        } catch (CannotRedoException ignored) {

        }
    }

    // runs the scanner on whatever text is currently in the editor
    // and shows the tokens in a popup

    private void tokenizeCurrentText() {
        // pulls whatever's in the text area right now and feeds it straight
        // into the part 2 scanner, kind of a nice way to test both parts at once tbh
        Lexer lexer = new Lexer(textArea.getText());
        List<Token> tokens = lexer.scanTokens();

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-6s %-6s %-14s %s%n", "LINE", "COL", "TYPE", "LEXEME"));
        for (Token token : tokens) {
            sb.append(token).append('\n');
        }
        // bad characters don't become tokens anymore, they get listed down here
        if (!lexer.getErrors().isEmpty()) {
            sb.append("\n=== Errors ===\n");
            for (String err : lexer.getErrors()) {
                sb.append(err).append('\n');
            }
        }

        JTextArea resultArea = new JTextArea(sb.toString(), 25, 55);
        resultArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        resultArea.setEditable(false);
        resultArea.setLineWrap(false);
        resultArea.setWrapStyleWord(false);

        JOptionPane.showMessageDialog(
                this,
                new JScrollPane(resultArea),
                "MatrixLang Tokens",
                JOptionPane.PLAIN_MESSAGE
        );
    }

    //runs the scanner then the parser on whatever text is currently in the editor
    //shows the result in the parser's message area
    private void parseCurrentText() {
        Lexer lexer = new Lexer(textArea.getText());
        List<Token> tokens = lexer.scanTokens();

        //characters the scanner cant recognize never become tokens so the parser wouldn't see them.
        //report them and stop instead of parsing a partial program
        if (!lexer.getErrors().isEmpty()) {
            StringBuilder sb = new StringBuilder("Cannot parse: the scanner found invalid characters.\n");
            for (String err : lexer.getErrors()) {
                sb.append(err).append('\n');
            }
            messageArea.setText(sb.toString());
            messageArea.setCaretPosition(0);
            return;
        }

        try {
            Parser parser = new Parser(tokens);
            Node tree = parser.parse();

            //semantic analyzer will run right after the parser using the symbol table the parser built
            //List<SemanticError> errors = new SemanticAnalyzer(tree, parser.getSymbolTable()).analyze();  UNCOMMENT ONCE SEMANTIC CLASSES ARE DONE

            //output format: symbol table first, then the semantic errors (if any)
            StringBuilder sb = new StringBuilder("Parse successful: no syntax errors.\n\n");
            sb.append("SYMBOL TABLE\n");
            sb.append(parser.getSymbolTable());
            sb.append('\n');
            /* UNCOMMENT ONCE SEMANTIC CLASSES ARE DONE
            if (errors.isEmpty()) {
                sb.append("No semantic errors.\n");
            } else {
                sb.append("SEMANTIC ERRORS (").append(errors.size()).append(")\n");
                for (SemanticError err : errors) {
                    sb.append(err).append('\n');
                }
            }
            */
            messageArea.setText(sb.toString());
        } catch (ParseException ex) {
            messageArea.setText(ex.getMessage());
        }

        messageArea.setCaretPosition(0);
    }


    //parse tree used to go in the message area, now that spot is for the symbol table and
    //semantic errors, so the tree gets its own popup like tokens do
    private void showParseTree() {
        Lexer lexer = new Lexer(textArea.getText());
        List<Token> tokens = lexer.scanTokens();

        String text;
        if (!lexer.getErrors().isEmpty()) {
            text = "Cannot parse: the scanner found invalid characters.\n" + String.join("\n", lexer.getErrors());
        } else {
            try {
                Node tree = new Parser(tokens).parse();
                text = tree.toTreeString();
            } catch (ParseException ex) {
                text = ex.getMessage();
            }
        }

        JTextArea resultArea = new JTextArea(text, 30, 60);
        resultArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        resultArea.setEditable(false);
        JOptionPane.showMessageDialog(this, new JScrollPane(resultArea), "MatrixLang Parse Tree",
                JOptionPane.PLAIN_MESSAGE);
    }

    private void markDirty() {
        setDirty(true);
    }

    // updates the title bar, adds a * when there are unsaved changes
    private void setDirty(boolean dirty) {
        this.dirty = dirty;
        String name = (currentFile != null) ? currentFile.getName() : "Untitled";
        setTitle("MatrixLang Text Editor - " + name + (dirty ? " *" : ""));
    }

    // asks to discard unsaved changes, returns false if the user cancels
    private boolean confirmDiscardUnsaved() {
        if (!dirty) return true;
        int choice = JOptionPane.showConfirmDialog(
                this,
                "You have unsaved changes. Discard them?",
                "Unsaved Changes",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        return choice == JOptionPane.YES_OPTION;
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
    }
}