package com.fiskmods.fsk;

import java.util.Collections;
import java.util.List;

/**
 * Compiled {@code .fsk} animation script consisting of sequential variable/out statements.
 */
public final class FskScript {

    public enum AssignOp {
        SET, ADD, SUB, MUL, DIV
    }

    @FunctionalInterface
    public interface Statement {
        void execute(FskEvalContext ctx);
    }

    public record AssignStatement(String varName, AssignOp op, FskExpr expr) implements Statement {
        @Override
        public void execute(FskEvalContext ctx) {
            double rhs = expr.eval(ctx);
            double cur = ctx.get(varName);
            double next = switch (op) {
                case SET -> rhs;
                case ADD -> cur + rhs;
                case SUB -> cur - rhs;
                case MUL -> cur * rhs;
                case DIV -> rhs == 0.0 ? 0.0 : cur / rhs;
            };
            ctx.set(varName, next);
        }
    }

    public record LerpStatement(String varName, FskExpr weightExpr, FskExpr targetExpr, boolean angle) implements Statement {
        @Override
        public void execute(FskEvalContext ctx) {
            double weight = weightExpr.eval(ctx);
            double target = targetExpr.eval(ctx);
            double cur = ctx.get(varName);
            double next = angle ? FskExpr.lerpAngle(weight, cur, target) : FskExpr.lerp(weight, cur, target);
            ctx.set(varName, next);
        }
    }

    public record OutStatement(String type, List<FskExpr> args) implements Statement {
        @Override
        public void execute(FskEvalContext ctx) {
            FskEvalContext.OutTransform out = ctx.getOut();
            switch (type) {
                case "firstPerson" -> out.firstPerson = !args.isEmpty() && args.get(0).eval(ctx) != 0.0;
                case "pivot" -> {
                    out.ops.add(new FskEvalContext.BodyOp(FskEvalContext.BodyOp.Kind.PIVOT,
                            (float) evalArg(0, ctx), (float) evalArg(1, ctx), (float) evalArg(2, ctx), 0f, out.firstPerson));
                    out.pivotX += (float) evalArg(0, ctx);
                    out.pivotY += (float) evalArg(1, ctx);
                    out.pivotZ += (float) evalArg(2, ctx);
                }
                case "translate" -> {
                    out.ops.add(new FskEvalContext.BodyOp(FskEvalContext.BodyOp.Kind.TRANSLATE,
                            (float) evalArg(0, ctx), (float) evalArg(1, ctx), (float) evalArg(2, ctx), 0f, out.firstPerson));
                    out.translateX += (float) evalArg(0, ctx);
                    out.translateY += (float) evalArg(1, ctx);
                    out.translateZ += (float) evalArg(2, ctx);
                }
                case "rotate" -> {
                    out.ops.add(new FskEvalContext.BodyOp(FskEvalContext.BodyOp.Kind.ROTATE,
                            (float) evalArg(1, ctx), (float) evalArg(2, ctx), (float) evalArg(3, ctx), (float) evalArg(0, ctx), out.firstPerson));
                    out.rotations.add(new FskEvalContext.RotateOp(
                        (float) evalArg(0, ctx),
                        (float) evalArg(1, ctx),
                        (float) evalArg(2, ctx),
                        (float) evalArg(3, ctx)
                ));
                }
                default -> {
                    // Ignore unknown out directives safely
                }
            }
        }

        private double evalArg(int index, FskEvalContext ctx) {
            return index < args.size() ? args.get(index).eval(ctx) : 0.0;
        }
    }

    private final String sourceName;
    private final List<Statement> statements;

    public FskScript(String sourceName, List<Statement> statements) {
        this.sourceName = sourceName;
        this.statements = Collections.unmodifiableList(statements);
    }

    public String getSourceName() {
        return sourceName;
    }

    public List<Statement> getStatements() {
        return statements;
    }

    public void evaluate(FskEvalContext ctx) {
        for (Statement stmt : statements) {
            stmt.execute(ctx);
        }
    }
}
