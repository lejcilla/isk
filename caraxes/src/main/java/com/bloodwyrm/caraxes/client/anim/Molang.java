package com.bloodwyrm.caraxes.client.anim;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Molang {
    private Molang() {
    }

    public static Molang.Expr constant(double value) {
        return new Molang.Const(value);
    }

    public static Molang.Expr parse(String source) {
        Molang.Parser p = new Molang.Parser(source.toLowerCase(Locale.ROOT));
        Molang.Expr e = p.ternary();
        p.skipWs();
        if (p.pos < p.src.length() && p.src.charAt(p.pos) == ';') {
            p.pos++;
        }

        p.skipWs();
        if (p.pos != p.src.length()) {
            throw new IllegalArgumentException("Unexpected '" + p.src.substring(p.pos) + "' in Molang: " + source);
        } else {
            return fold(e);
        }
    }

    private static Molang.Expr fold(Molang.Expr e) {
        if (e instanceof Molang.Const) {
            return e;
        } else {
            try {
                double v = e.eval(name -> {
                    throw new IllegalStateException();
                });
                return new Molang.Const(v);
            } catch (IllegalStateException var31) {
                return e;
            }
        }
    }

    static record Const(double value) implements Molang.Expr {
        @Override
        public double eval(Molang.Context ctx) {
            return this.value;
        }

        @Override
        public boolean isConstant() {
            return true;
        }
    }

    public interface Context {
        double get(String var1);
    }

    @FunctionalInterface
    public interface Expr {
        double eval(Molang.Context var1);

        default boolean isConstant() {
            return false;
        }
    }

    static final class Parser {
        final String src;
        int pos;

        Parser(String src) {
            this.src = src;
        }

        void skipWs() {
            while (this.pos < this.src.length() && Character.isWhitespace(this.src.charAt(this.pos))) {
                this.pos++;
            }
        }

        boolean eat(String token) {
            this.skipWs();
            if (this.src.startsWith(token, this.pos)) {
                this.pos = this.pos + token.length();
                return true;
            } else {
                return false;
            }
        }

        Molang.Expr ternary() {
            Molang.Expr cond = this.or();
            if (this.eat("?")) {
                Molang.Expr a = this.ternary();
                if (!this.eat(":")) {
                    throw new IllegalArgumentException("Expected ':' in " + this.src);
                } else {
                    Molang.Expr b = this.ternary();
                    return c -> cond.eval(c) != 0.0 ? a.eval(c) : b.eval(c);
                }
            } else {
                return cond;
            }
        }

        Molang.Expr or() {
            Molang.Expr l = this.and();

            while (this.eat("||")) {
                Molang.Expr a = l;
                Molang.Expr b = this.and();
                l = c -> a.eval(c) == 0.0 && b.eval(c) == 0.0 ? 0.0 : 1.0;
            }

            return l;
        }

        Molang.Expr and() {
            Molang.Expr l = this.comparison();

            while (this.eat("&&")) {
                Molang.Expr a = l;
                Molang.Expr b = this.comparison();
                l = c -> a.eval(c) != 0.0 && b.eval(c) != 0.0 ? 1.0 : 0.0;
            }

            return l;
        }

        Molang.Expr comparison() {
            Molang.Expr l = this.additive();

            while (true) {
                Molang.Expr a = l;
                if (this.eat("<=")) {
                    Molang.Expr b = this.additive();
                    l = c -> a.eval(c) <= b.eval(c) ? 1.0 : 0.0;
                } else if (this.eat(">=")) {
                    Molang.Expr b = this.additive();
                    l = c -> a.eval(c) >= b.eval(c) ? 1.0 : 0.0;
                } else if (this.eat("==")) {
                    Molang.Expr b = this.additive();
                    l = c -> a.eval(c) == b.eval(c) ? 1.0 : 0.0;
                } else if (this.eat("!=")) {
                    Molang.Expr b = this.additive();
                    l = c -> a.eval(c) != b.eval(c) ? 1.0 : 0.0;
                } else if (this.eat("<")) {
                    Molang.Expr b = this.additive();
                    l = c -> a.eval(c) < b.eval(c) ? 1.0 : 0.0;
                } else {
                    if (!this.eat(">")) {
                        return l;
                    }

                    Molang.Expr b = this.additive();
                    l = c -> a.eval(c) > b.eval(c) ? 1.0 : 0.0;
                }
            }
        }

        Molang.Expr additive() {
            Molang.Expr l = this.multiplicative();

            while (true) {
                Molang.Expr a = l;
                if (this.eat("+")) {
                    Molang.Expr b = this.multiplicative();
                    l = c -> a.eval(c) + b.eval(c);
                } else {
                    if (!this.eat("-")) {
                        return l;
                    }

                    Molang.Expr b = this.multiplicative();
                    l = c -> a.eval(c) - b.eval(c);
                }
            }
        }

        Molang.Expr multiplicative() {
            Molang.Expr l = this.unary();

            while (true) {
                Molang.Expr a = l;
                if (this.eat("*")) {
                    Molang.Expr b = this.unary();
                    l = c -> a.eval(c) * b.eval(c);
                } else {
                    if (!this.eat("/")) {
                        return l;
                    }

                    Molang.Expr b = this.unary();
                    l = c -> {
                        double d = b.eval(c);
                        return d == 0.0 ? 0.0 : a.eval(c) / d;
                    };
                }
            }
        }

        Molang.Expr unary() {
            if (this.eat("-")) {
                Molang.Expr e = this.unary();
                return c -> -e.eval(c);
            } else if (this.eat("+")) {
                return this.unary();
            } else if (this.eat("!")) {
                Molang.Expr e = this.unary();
                return c -> e.eval(c) == 0.0 ? 1.0 : 0.0;
            } else {
                return this.primary();
            }
        }

        Molang.Expr primary() {
            this.skipWs();
            if (this.pos >= this.src.length()) {
                throw new IllegalArgumentException("Unexpected end of Molang: " + this.src);
            } else {
                char ch = this.src.charAt(this.pos);
                if (ch == '(') {
                    this.pos++;
                    Molang.Expr e = this.ternary();
                    if (!this.eat(")")) {
                        throw new IllegalArgumentException("Expected ')' in " + this.src);
                    } else {
                        return e;
                    }
                } else if (Character.isDigit(ch) || ch == '.') {
                    int start = this.pos;

                    while (this.pos < this.src.length() && (Character.isDigit(this.src.charAt(this.pos)) || this.src.charAt(this.pos) == '.')) {
                        this.pos++;
                    }

                    if (this.pos < this.src.length() && this.src.charAt(this.pos) == 'f') {
                        this.pos++;
                    }

                    return new Molang.Const(Double.parseDouble(this.src.substring(start, this.pos).replace("f", "")));
                } else if (!Character.isLetter(ch) && ch != '_') {
                    throw new IllegalArgumentException("Unexpected '" + ch + "' in Molang: " + this.src);
                } else {
                    int start = this.pos;

                    while (
                        this.pos < this.src.length()
                            && (Character.isLetterOrDigit(this.src.charAt(this.pos)) || this.src.charAt(this.pos) == '_' || this.src.charAt(this.pos) == '.')
                    ) {
                        this.pos++;
                    }

                    String name = this.src.substring(start, this.pos);
                    if (!this.eat("(")) {
                        return this.variable(name);
                    } else {
                        List<Molang.Expr> args = new ArrayList<>();
                        if (!this.eat(")")) {
                            do {
                                args.add(this.ternary());
                            } while (this.eat(","));

                            if (!this.eat(")")) {
                                throw new IllegalArgumentException("Expected ')' after arguments in " + this.src);
                            }
                        }

                        return this.function(name, args);
                    }
                }
            }
        }

        Molang.Expr variable(String name) {
            if (name.equals("math.pi")) {
                return new Molang.Const(Math.PI);
            } else {
                if (name.startsWith("q.")) {
                    name = "query." + name.substring(2);
                } else if (name.startsWith("v.")) {
                    name = "variable." + name.substring(2);
                } else if (name.startsWith("t.")) {
                    name = "temp." + name.substring(2);
                }

                String key = name;
                return c -> c.get(key);
            }
        }

        Molang.Expr function(String name, List<Molang.Expr> a) {
            if (!name.startsWith("query.") && !name.startsWith("q.")) {
                return switch (name) {
                    case "math.sin" -> c -> Math.sin(Math.toRadians(a.get(0).eval(c)));
                    case "math.cos" -> c -> Math.cos(Math.toRadians(a.get(0).eval(c)));
                    case "math.asin" -> c -> Math.toDegrees(Math.asin(a.get(0).eval(c)));
                    case "math.acos" -> c -> Math.toDegrees(Math.acos(a.get(0).eval(c)));
                    case "math.atan" -> c -> Math.toDegrees(Math.atan(a.get(0).eval(c)));
                    case "math.atan2" -> c -> Math.toDegrees(Math.atan2(a.get(0).eval(c), a.get(1).eval(c)));
                    case "math.abs" -> c -> Math.abs(a.get(0).eval(c));
                    case "math.sqrt" -> c -> Math.sqrt(a.get(0).eval(c));
                    case "math.pow" -> c -> Math.pow(a.get(0).eval(c), a.get(1).eval(c));
                    case "math.exp" -> c -> Math.exp(a.get(0).eval(c));
                    case "math.ln" -> c -> Math.log(a.get(0).eval(c));
                    case "math.floor" -> c -> Math.floor(a.get(0).eval(c));
                    case "math.ceil" -> c -> Math.ceil(a.get(0).eval(c));
                    case "math.round" -> c -> (double)Math.round(a.get(0).eval(c));
                    case "math.trunc" -> c -> (double)((long)a.get(0).eval(c));
                    case "math.mod" -> c -> a.get(0).eval(c) % a.get(1).eval(c);
                    case "math.min" -> c -> Math.min(a.get(0).eval(c), a.get(1).eval(c));
                    case "math.max" -> c -> Math.max(a.get(0).eval(c), a.get(1).eval(c));
                    case "math.clamp" -> c -> Math.max(a.get(1).eval(c), Math.min(a.get(2).eval(c), a.get(0).eval(c)));
                    case "math.lerp" -> c -> {
                    double x = a.get(0).eval(c);
                    return x + (a.get(1).eval(c) - x) * a.get(2).eval(c);
                };
                    case "math.lerprotate" -> c -> {
                    double x = a.get(0).eval(c);
                    double y = a.get(1).eval(c);
                    double t = a.get(2).eval(c);
                    double d = ((y - x) % 360.0 + 540.0) % 360.0 - 180.0;
                    return x + d * t;
                };
                    case "math.hermite_blend" -> c -> {
                    double t = a.get(0).eval(c);
                    return 3.0 * t * t - 2.0 * t * t * t;
                };
                    default -> throw new IllegalArgumentException("Unsupported Molang function " + name);
                };
            } else {
                return this.variable(name);
            }
        }
    }
}
