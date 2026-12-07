package parser;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

//builds the LL(1) parse table from our grammar using FIRST, FOLLOW and PREDICT
//the parser uses this to know which production to pick for each token
/**
 * @author Kevyn Victor Salonga
 * @author Domenic Doyle
 * @author Ryan Stencavage
 */
public class ParseTable {

    //means empty
    public static final String EPS = "ε";

    private final Grammar grammar;
    private final Map<String, Set<String>> first = new HashMap<>();
    private final Map<String, Set<String>> follow = new HashMap<>();
    private final Map<Grammar.Production, Set<String>> predict = new LinkedHashMap<>();
    //table.get("ST").get("INT") gives the production to use
    private final Map<String, Map<String, Grammar.Production>> table = new HashMap<>();

    public ParseTable(Grammar grammar) {
        this.grammar = grammar;
        computeFirst();
        computeFollow();
        computePredict();
        buildTable();
    }

    public boolean isTerminal(String symbol) {
        return !grammar.isNonterminal(symbol);
    }

    //FIRST of a list of symbols, has ε in it if the whole list can be empty
    public Set<String> firstOf(List<String> symbols) {
        Set<String> result = new LinkedHashSet<>();
        for (String s : symbols) {
            //action symbols match no token, they are invisible to FIRST/FOLLOW
            if (Grammar.isAction(s)) continue;
            if (isTerminal(s)) {
                result.add(s);
                return result;
            }
            Set<String> f = first.get(s);
            for (String t : f) if (!t.equals(EPS)) result.add(t);
            if (!f.contains(EPS)) return result;
        }
        result.add(EPS);
        return result;
    }

    //FIRST = what tokens a nonterminal can start with
    //keeps looping until nothing changes
    private void computeFirst() {
        for (String nt : grammar.getNonterminals()) first.put(nt, new LinkedHashSet<>());
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Grammar.Production p : grammar.getProductions()) {
                if (first.get(p.lhs).addAll(firstOf(p.rhs))) changed = true;
            }
        }
    }

    //FOLLOW = what tokens can come right after a nonterminal
    //look at whatever is after it in each production, if that can be empty
    //then add the FOLLOW of the left side too
    private void computeFollow() {
        for (String nt : grammar.getNonterminals()) follow.put(nt, new LinkedHashSet<>());
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Grammar.Production p : grammar.getProductions()) {
                for (int i = 0; i < p.rhs.size(); i++) {
                    String b = p.rhs.get(i);
                    if (isTerminal(b) || Grammar.isAction(b)) continue;
                    Set<String> restFirst = firstOf(p.rhs.subList(i + 1, p.rhs.size()));
                    for (String t : restFirst) {
                        if (!t.equals(EPS) && follow.get(b).add(t)) changed = true;
                    }
                    if (restFirst.contains(EPS) && follow.get(b).addAll(follow.get(p.lhs))) changed = true;
                }
            }
        }
    }

    //PREDICT = which tokens mean we should use this production
    //its the FIRST of the right side, plus FOLLOW of the left side if the right side can be empty
    private void computePredict() {
        for (Grammar.Production p : grammar.getProductions()) {
            Set<String> f = firstOf(p.rhs);
            Set<String> set = new LinkedHashSet<>();
            for (String t : f) if (!t.equals(EPS)) set.add(t);
            if (f.contains(EPS)) set.addAll(follow.get(p.lhs));
            predict.put(p, set);
        }
    }

    //fill the table using PREDICT
    //if a spot already has a different production then the grammar isnt LL(1)
    private void buildTable() {
        for (String nt : grammar.getNonterminals()) table.put(nt, new LinkedHashMap<>());
        for (Grammar.Production p : grammar.getProductions()) {
            for (String t : predict.get(p)) {
                Grammar.Production old = table.get(p.lhs).put(t, p);
                if (old != null && old != p) {
                    throw new IllegalStateException("Grammar is not LL(1): conflict at [" + p.lhs + ", " + t
                            + "] between " + old + "  and  " + p);
                }
            }
        }
    }

    //returns null if theres nothing in the table for this, which means syntax error
    public Grammar.Production getProduction(String nonterminal, String terminal) {
        return table.get(nonterminal).get(terminal);
    }

    //gets the ε production for a nonterminal, null if it doesnt have one
    public Grammar.Production getEpsilonProduction(String nonterminal) {
        for (Grammar.Production p : grammar.getProductions()) {
            if (p.lhs.equals(nonterminal) && p.rhs.isEmpty()) return p;
        }
        return null;
    }

    public Set<String> getFirst(String nonterminal) {
        return first.get(nonterminal);
    }

    public Set<String> getFollow(String nonterminal) {
        return follow.get(nonterminal);
    }

    public Set<String> getPredict(Grammar.Production p) {
        return predict.get(p);
    }

    //prints all the FIRST, FOLLOW and PREDICT sets so we can check them
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("FIRST / FOLLOW\n");
        for (String nt : grammar.getNonterminals()) {
            sb.append(String.format("%-10s FIRST = %-40s FOLLOW = %s%n", nt, first.get(nt), follow.get(nt)));
        }
        sb.append("\nPREDICT\n");
        for (Grammar.Production p : grammar.getProductions()) {
            sb.append(String.format("%-45s %s%n", p, predict.get(p)));
        }
        return sb.toString();
    }
}