package com.fiskmods.fsk;

import java.util.ArrayList;
import java.util.List;

/**
 * Tokenizer and recursive-descent parser for FiskHeroes {@code .fsk} keyframe/expression animation files.
 */
public final class FskParser {

    private enum TokenType {
        NUMBER, VAR, IDENT, STRING,
        LPAREN, RPAREN, COMMA,
        PLUS, MINUS, STAR, SLASH, CARET, PERCENT, PRIME,
        EQ, PLUSEQ, MINUSEQ, STAREQ, SLASHEQ,
        AT, ARROW, ANGLE_ARROW,
        LT, LE, GT, GE, EQEQ, NEQ, ANDAND, OROR, BANG,
        NEWLINE, EOF
    }

    private record Token(TokenType type, String text, double number, int line) {}

    private final List<Token> tokens;
    private int pos = 0;

    private FskParser(List<Token> tokens) {
        this.tokens = tokens;
    }

    public static FskScript parse(String sourceName, String source) {
        List<Token> toks = tokenize(source);
        FskParser parser = new FskParser(toks);
        return parser.parseScript(sourceName);
    }

    private FskScript parseScript(String sourceName) {
        List<FskScript.Statement> statements = new ArrayList<>();
        while (!check(TokenType.EOF)) {
            while (match(TokenType.NEWLINE)) {
                // skip blank lines
            }
            if (check(TokenType.EOF)) {
                break;
            }
            statements.add(parseStatement());
            if (!check(TokenType.EOF)) {
                consume(TokenType.NEWLINE, "Expected end of line after statement");
            }
        }
        return new FskScript(sourceName, statements);
    }

    private FskScript.Statement parseStatement() {
        if (check(TokenType.IDENT) && "out".equals(peek().text())) {
            advance();
            Token outType = consume(TokenType.STRING, "Expected output type string after 'out'");
            consume(TokenType.LPAREN, "Expected '(' after out type");
            List<FskExpr> args = new ArrayList<>();
            if (!check(TokenType.RPAREN)) {
                do {
                    args.add(parseExpr());
                } while (match(TokenType.COMMA));
            }
            consume(TokenType.RPAREN, "Expected ')' after out arguments");
            return new FskScript.OutStatement(outType.text(), args);
        }

        Token varTok = consume(TokenType.VAR, "Expected '{var}' or 'out' at start of statement");
        String varName = varTok.text();

        if (match(TokenType.AT)) {
            FskExpr weight = parseExpr();
            boolean angle;
            if (match(TokenType.ARROW)) {
                angle = false;
            } else if (match(TokenType.ANGLE_ARROW)) {
                angle = true;
            } else {
                throw error(peek(), "Expected '->' or '-\\'>' after '@' weight");
            }
            FskExpr target = parseExpr();
            return new FskScript.LerpStatement(varName, weight, target, angle);
        }

        FskScript.AssignOp op;
        if (match(TokenType.EQ)) op = FskScript.AssignOp.SET;
        else if (match(TokenType.PLUSEQ)) op = FskScript.AssignOp.ADD;
        else if (match(TokenType.MINUSEQ)) op = FskScript.AssignOp.SUB;
        else if (match(TokenType.STAREQ)) op = FskScript.AssignOp.MUL;
        else if (match(TokenType.SLASHEQ)) op = FskScript.AssignOp.DIV;
        else throw error(peek(), "Expected assignment operator after {" + varName + "}");

        FskExpr rhs = parseExpr();
        return new FskScript.AssignStatement(varName, op, rhs);
    }

    private FskExpr parseExpr() {
        return parseOr();
    }

    private FskExpr parseOr() {
        FskExpr left = parseAnd();
        while (match(TokenType.OROR)) {
            FskExpr right = parseAnd();
            FskExpr l = left;
            left = ctx -> (l.eval(ctx) != 1.0 && right.eval(ctx) != 1.0) ? 0.0 : 1.0; // original OR
        }
        return left;
    }

    private FskExpr parseAnd() {
        FskExpr left = parseEquality();
        while (match(TokenType.ANDAND)) {
            FskExpr right = parseEquality();
            FskExpr l = left;
            left = ctx -> (l.eval(ctx) == 1.0 && right.eval(ctx) == 1.0) ? 1.0 : 0.0; // original AND
        }
        return left;
    }

    private FskExpr parseEquality() {
        FskExpr left = parseComparison();
        while (check(TokenType.EQEQ) || check(TokenType.NEQ)) {
            TokenType op = advance().type();
            FskExpr right = parseComparison();
            FskExpr l = left;
            left = op == TokenType.EQEQ
                    ? ctx -> Math.abs(l.eval(ctx) - right.eval(ctx)) < 1e-9 ? 1.0 : 0.0
                    : ctx -> Math.abs(l.eval(ctx) - right.eval(ctx)) >= 1e-9 ? 1.0 : 0.0;
        }
        return left;
    }

    private FskExpr parseComparison() {
        FskExpr left = parseAdd();
        while (check(TokenType.LT) || check(TokenType.LE) || check(TokenType.GT) || check(TokenType.GE)) {
            TokenType op = advance().type();
            FskExpr right = parseAdd();
            FskExpr l = left;
            left = switch (op) {
                case LT -> ctx -> l.eval(ctx) < right.eval(ctx) ? 1.0 : 0.0;
                case LE -> ctx -> l.eval(ctx) <= right.eval(ctx) ? 1.0 : 0.0;
                case GT -> ctx -> l.eval(ctx) > right.eval(ctx) ? 1.0 : 0.0;
                case GE -> ctx -> l.eval(ctx) >= right.eval(ctx) ? 1.0 : 0.0;
                default -> throw new IllegalStateException();
            };
        }
        return left;
    }

    private FskExpr parseAdd() {
        FskExpr left = parseMul();
        while (check(TokenType.PLUS) || check(TokenType.MINUS)) {
            TokenType op = advance().type();
            FskExpr right = parseMul();
            FskExpr l = left;
            left = op == TokenType.PLUS
                    ? ctx -> l.eval(ctx) + right.eval(ctx)
                    : ctx -> l.eval(ctx) - right.eval(ctx);
        }
        return left;
    }

    private FskExpr parseMul() {
        FskExpr left = parseUnary();
        while (true) {
            if (match(TokenType.STAR)) {
                FskExpr right = parseUnary();
                FskExpr l = left;
                left = ctx -> l.eval(ctx) * right.eval(ctx);
            } else if (match(TokenType.SLASH)) {
                FskExpr right = parseUnary();
                FskExpr l = left;
                left = ctx -> {
                    double d = right.eval(ctx);
                    return d == 0.0 ? 0.0 : l.eval(ctx) / d;
                };
            } else if (match(TokenType.PERCENT)) {
                FskExpr right = parseUnary();
                FskExpr l = left;
                left = ctx -> l.eval(ctx) % right.eval(ctx);
            } else if (startsImplicitFactor(peek().type())) {
                FskExpr right = parsePower();
                FskExpr l = left;
                left = ctx -> l.eval(ctx) * right.eval(ctx);
            } else {
                break;
            }
        }
        return left;
    }

    private static boolean startsImplicitFactor(TokenType type) {
        return type == TokenType.NUMBER
                || type == TokenType.VAR
                || type == TokenType.LPAREN
                || type == TokenType.IDENT;
    }

    private FskExpr parseUnary() {
        if (match(TokenType.MINUS)) {
            FskExpr inner = parseUnary();
            return ctx -> -inner.eval(ctx);
        }
        if (match(TokenType.PLUS)) {
            return parseUnary();
        }
        if (match(TokenType.BANG)) {
            FskExpr inner = parseUnary();
            return ctx -> inner.eval(ctx) == 1.0 ? 0.0 : 1.0; // original NOT
        }
        return parsePower();
    }

    private FskExpr parsePower() {
        FskExpr base = parsePostfix();
        if (match(TokenType.CARET)) {
            FskExpr exp = parseUnary();
            return ctx -> Math.pow(base.eval(ctx), exp.eval(ctx));
        }
        return base;
    }

    private FskExpr parsePostfix() {
        FskExpr expr = parsePrimary();
        while (match(TokenType.PRIME)) {
            FskExpr inner = expr;
            expr = ctx -> Math.toRadians(inner.eval(ctx));
        }
        return expr;
    }

    private FskExpr parsePrimary() {
        Token t = peek();
        switch (t.type()) {
            case NUMBER -> {
                advance();
                double v = t.number();
                return ctx -> v;
            }
            case VAR -> {
                advance();
                String name = t.text();
                return ctx -> ctx.get(name);
            }
            case LPAREN -> {
                advance();
                FskExpr inner = parseExpr();
                consume(TokenType.RPAREN, "Expected ')'");
                return inner;
            }
            case IDENT -> {
                advance();
                String ident = t.text();
                if ("pi".equals(ident)) {
                    return ctx -> Math.PI;
                }
                if ("true".equals(ident)) {
                    return ctx -> 1.0;
                }
                if ("e".equals(ident) && !check(TokenType.LPAREN)) {
                    return ctx -> Math.E;
                }
                if ("false".equals(ident)) {
                    return ctx -> 0.0;
                }
                List<FskExpr> args = new ArrayList<>();
                if (match(TokenType.LPAREN)) {
                    if (!check(TokenType.RPAREN)) {
                        do {
                            args.add(parseExpr());
                        } while (match(TokenType.COMMA));
                    }
                    consume(TokenType.RPAREN, "Expected ')' after function arguments for " + ident);
                } else {
                    // Bare single-argument prefix function call, e.g. `curve {data}`, `abs {strafe}`, `acos clamp(...)`
                    args.add(parsePower());
                }
                return ctx -> {
                    double[] vals = new double[args.size()];
                    for (int i = 0; i < args.size(); i++) {
                        vals[i] = args.get(i).eval(ctx);
                    }
                    return FskExpr.invokeFunction(ident, vals);
                };
            }
            // Hero packs have the odd "+=-=78.3": read the stray "-=" as a minus sign
            case MINUSEQ -> {
                advance();
                FskExpr value = parsePower();
                return ctx -> -value.eval(ctx);
            }
            default -> throw error(t, "Unexpected token '" + t.text() + "' in expression");
        }
    }

    private boolean check(TokenType type) {
        return peek().type() == type;
    }

    private boolean match(TokenType type) {
        if (check(type)) {
            advance();
            return true;
        }
        return false;
    }

    private Token advance() {
        Token cur = tokens.get(pos);
        if (cur.type() != TokenType.EOF) {
            pos++;
        }
        return cur;
    }

    private Token peek() {
        return tokens.get(pos);
    }

    private Token consume(TokenType type, String message) {
        if (check(type)) {
            return advance();
        }
        throw error(peek(), message + " (found '" + peek().text() + "')");
    }

    private static IllegalArgumentException error(Token tok, String msg) {
        return new IllegalArgumentException("FSK parse error at line " + tok.line() + ": " + msg);
    }

    private static List<Token> tokenize(String src) {
        List<Token> out = new ArrayList<>();
        int len = src.length();
        int i = 0;
        int line = 1;

        while (i < len) {
            char c = src.charAt(i);
            if (c == '\r') {
                i++;
                continue;
            }
            if (c == '\n') {
                if (out.isEmpty() || out.get(out.size() - 1).type() != TokenType.NEWLINE) {
                    out.add(new Token(TokenType.NEWLINE, "\\n", 0, line));
                }
                line++;
                i++;
                continue;
            }
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == ';') {
                while (i < len && src.charAt(i) != '\n') {
                    i++;
                }
                continue;
            }
            if (c == '{') {
                int end = src.indexOf('}', i + 1);
                if (end < 0) {
                    throw new IllegalArgumentException("Unclosed '{' at line " + line);
                }
                String var = src.substring(i + 1, end).trim();
                out.add(new Token(TokenType.VAR, var, 0, line));
                i = end + 1;
                continue;
            }
            if (c == '"') {
                int end = src.indexOf('"', i + 1);
                if (end < 0) {
                    throw new IllegalArgumentException("Unclosed string literal at line " + line);
                }
                out.add(new Token(TokenType.STRING, src.substring(i + 1, end), 0, line));
                i = end + 1;
                continue;
            }
            if (Character.isDigit(c) || (c == '.' && i + 1 < len && Character.isDigit(src.charAt(i + 1)))) {
                int start = i;
                boolean seenDot = (c == '.');
                i++;
                while (i < len) {
                    char nc = src.charAt(i);
                    if (Character.isDigit(nc)) {
                        i++;
                    } else if (nc == '.' && !seenDot) {
                        seenDot = true;
                        i++;
                    } else {
                        break;
                    }
                }
                String numStr = src.substring(start, i);
                out.add(new Token(TokenType.NUMBER, numStr, Double.parseDouble(numStr), line));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                i++;
                while (i < len) {
                    char nc = src.charAt(i);
                    if (Character.isLetterOrDigit(nc) || nc == '_') {
                        i++;
                    } else {
                        break;
                    }
                }
                out.add(new Token(TokenType.IDENT, src.substring(start, i), 0, line));
                continue;
            }

            // Two- and three-char operators
            if (c == '-' && i + 2 < len && src.charAt(i + 1) == '\'' && src.charAt(i + 2) == '>') {
                out.add(new Token(TokenType.ANGLE_ARROW, "-'>", 0, line));
                i += 3;
                continue;
            }
            if (c == '-' && i + 1 < len && src.charAt(i + 1) == '>') {
                out.add(new Token(TokenType.ARROW, "->", 0, line));
                i += 2;
                continue;
            }
            if (c == '+' && i + 1 < len && src.charAt(i + 1) == '=') {
                out.add(new Token(TokenType.PLUSEQ, "+=", 0, line));
                i += 2;
                continue;
            }
            if (c == '-' && i + 1 < len && src.charAt(i + 1) == '=') {
                out.add(new Token(TokenType.MINUSEQ, "-=", 0, line));
                i += 2;
                continue;
            }
            if (c == '*' && i + 1 < len && src.charAt(i + 1) == '=') {
                out.add(new Token(TokenType.STAREQ, "*=", 0, line));
                i += 2;
                continue;
            }
            if (c == '/' && i + 1 < len && src.charAt(i + 1) == '=') {
                out.add(new Token(TokenType.SLASHEQ, "/=", 0, line));
                i += 2;
                continue;
            }
            if (c == '=' && i + 1 < len && src.charAt(i + 1) == '=') {
                out.add(new Token(TokenType.EQEQ, "==", 0, line));
                i += 2;
                continue;
            }
            if (c == '!' && i + 1 < len && src.charAt(i + 1) == '=') {
                out.add(new Token(TokenType.NEQ, "!=", 0, line));
                i += 2;
                continue;
            }
            if (c == '<' && i + 1 < len && src.charAt(i + 1) == '=') {
                out.add(new Token(TokenType.LE, "<=", 0, line));
                i += 2;
                continue;
            }
            if (c == '>' && i + 1 < len && src.charAt(i + 1) == '=') {
                out.add(new Token(TokenType.GE, ">=", 0, line));
                i += 2;
                continue;
            }
            if (c == '&' && i + 1 < len && src.charAt(i + 1) == '&') {
                out.add(new Token(TokenType.ANDAND, "&&", 0, line));
                i += 2;
                continue;
            }
            if (c == '|' && i + 1 < len && src.charAt(i + 1) == '|') {
                out.add(new Token(TokenType.OROR, "||", 0, line));
                i += 2;
                continue;
            }

            TokenType single = switch (c) {
                case '(' -> TokenType.LPAREN;
                case ')' -> TokenType.RPAREN;
                case ',' -> TokenType.COMMA;
                case '+' -> TokenType.PLUS;
                case '-' -> TokenType.MINUS;
                case '*' -> TokenType.STAR;
                case '/' -> TokenType.SLASH;
                case '^' -> TokenType.CARET;
                case '%' -> TokenType.PERCENT;
                case '\'' -> TokenType.PRIME;
                case '=' -> TokenType.EQ;
                case '@' -> TokenType.AT;
                case '<' -> TokenType.LT;
                case '>' -> TokenType.GT;
                case '!' -> TokenType.BANG;
                default -> throw new IllegalArgumentException("Unexpected character '" + c + "' at line " + line);
            };
            out.add(new Token(single, String.valueOf(c), 0, line));
            i++;
        }

        out.add(new Token(TokenType.EOF, "", 0, line));
        return out;
    }
}
