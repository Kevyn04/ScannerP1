package parser;

import lexer.Token;
import lexer.TokenType;

//thrown by parser the moment it hits a syntax error
//the message is formatted so the GUI can just print getMessage()
public class ParseException extends RuntimeException {

    //found = the token the parser was looking at when it failed
    //expected = plain English description of what would have been legal there
    public ParseException(Token found, String expected) {
        super("Syntax error at line " + found.line + ", col " + found.column +
                ": expected " + expected + " but found " + what(found));
    }

    //for when there is so many different tokens listing them not necessary
    public ParseException(Token found) {
        super("Syntax error at line " + found.line + ", col " + found.column + ": unexpected " + what(found));
    }

    //describe the token we found. the EOF token has no text so use words instead of ''
    private static String what(Token found) {
        if (found.type == TokenType.EOF) {
            return "end of input";
        } else {
            return "'" + found.lexeme + "'";
        }
    }
}