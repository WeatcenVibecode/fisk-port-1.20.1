package com.fiskmods.fsk;

/**
 * Compiled expression node and built-in math functions for {@code .fsk} animations.
 */
@FunctionalInterface
public interface FskExpr {
    double eval(FskEvalContext ctx);

    /** Original {@code FskMath.curve}: sine ease {@code (sin((2x-1)*PI/2)+1)/2}, input clamped to 0..1. */
    static double curve(double x) {
        double c = clamp(x, 0.0, 1.0);
        return (Math.sin((c * 2.0 - 1.0) * Math.PI / 2.0) + 1.0) / 2.0;
    }

    static double clamp(double val, double min, double max) {
        return Math.max(min, Math.min(max, val));
    }

    static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    static double lerpAngle(double t, double a, double b) {
        double twoPi = 2.0 * Math.PI;
        double diff = (b - a) % twoPi;
        if (diff < -Math.PI) diff += twoPi;
        if (diff >= Math.PI) diff -= twoPi;
        return a + t * diff;
    }

    static double animate(double t, double duration, double delay) {
        if (duration <= 0.0) {
            return t >= delay ? 1.0 : 0.0;
        }
        return clamp((t - delay) / duration, 0.0, 1.0);
    }

    static double animate2(double t, double duration, double delay, double fadeIn, double fadeOut) {
        if (duration <= 0.0 || t <= delay || t >= delay + duration) {
            return 0.0;
        }
        double inFactor = fadeIn > 0.0 ? clamp((t - delay) / fadeIn, 0.0, 1.0) : 1.0;
        double outFactor = fadeOut > 0.0 ? clamp((delay + duration - t) / fadeOut, 0.0, 1.0) : 1.0;
        return Math.min(inFactor, outFactor);
    }

    static double invokeFunction(String name, double[] args) {
        return switch (name) {
            case "abs" -> Math.abs(arg(args, 0));
            case "acos" -> Math.acos(clamp(arg(args, 0), -1.0, 1.0));
            case "asin" -> Math.asin(clamp(arg(args, 0), -1.0, 1.0));
            case "atan" -> Math.atan(arg(args, 0));
            case "atan2" -> Math.atan2(arg(args, 0), arg(args, 1));
            case "cos" -> Math.cos(arg(args, 0));
            case "sin" -> Math.sin(arg(args, 0));
            case "tan" -> Math.tan(arg(args, 0));
            case "sqrt" -> Math.sqrt(Math.max(0.0, arg(args, 0)));
            case "log1p" -> Math.log1p(arg(args, 0));
            case "log" -> Math.log(arg(args, 0));
            case "exp" -> Math.exp(arg(args, 0));
            case "floor" -> Math.floor(arg(args, 0));
            case "ceil" -> Math.ceil(arg(args, 0));
            case "round" -> Math.rint(arg(args, 0));
            case "signum" -> Math.signum(arg(args, 0));
            case "curve" -> curve(arg(args, 0));
            case "min" -> Math.min(arg(args, 0), arg(args, 1));
            case "max" -> Math.max(arg(args, 0), arg(args, 1));
            case "clamp" -> clamp(arg(args, 0), arg(args, 1), arg(args, 2));
            case "lerp" -> lerp(arg(args, 0), arg(args, 1), arg(args, 2));
            case "animate" -> animate(arg(args, 0), arg(args, 1), arg(args, 2));
            case "animate2" -> animate2(arg(args, 0), arg(args, 1), arg(args, 2), arg(args, 3), arg(args, 4));
            case "if" -> arg(args, 0) != 0.0 ? arg(args, 1) : arg(args, 2);
            default -> throw new IllegalArgumentException("Unknown FSK function: " + name);
        };
    }

    private static double arg(double[] args, int index) {
        return index < args.length ? args[index] : 0.0;
    }
}
