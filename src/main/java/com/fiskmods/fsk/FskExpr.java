package com.fiskmods.fsk;

/**
 * Compiled expression node and built-in math functions for {@code .fsk} animations.
 */
@FunctionalInterface
public interface FskExpr {
    double eval(FskEvalContext ctx);

    /** Original {@code FskMath.curve}: sine ease {@code (sin((2x-1)*PI/2)+1)/2}; like the original it does not clamp. */
    static double curve(double x) {
        return (Math.sin((x * 2.0 - 1.0) * Math.PI / 2.0) + 1.0) / 2.0;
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

    /** Original {@code FskMath.animate}: progress through the window, and 0 both before and after it. */
    static double animate(double frame, double duration, double frameStart) {
        return frame > frameStart && frame <= frameStart + duration ? (frame - frameStart) / duration : 0.0;
    }

    static double wrapAngleTo180(double value) {
        value %= 360.0;
        if (value >= 180.0) value -= 360.0;
        if (value < -180.0) value += 360.0;
        return value;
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
            case "round" -> (double) Math.round(arg(args, 0));
            case "signum" -> Math.signum(arg(args, 0));
            case "curve" -> curve(arg(args, 0));
            case "min" -> Math.min(arg(args, 0), arg(args, 1));
            case "max" -> Math.max(arg(args, 0), arg(args, 1));
            case "clamp" -> clamp(arg(args, 0), arg(args, 1), arg(args, 2));
            case "lerp" -> lerp(arg(args, 0), arg(args, 1), arg(args, 2));
            case "animate" -> animate(arg(args, 0), arg(args, 1), arg(args, 2));
            case "animate2" -> animate2(arg(args, 0), arg(args, 1), arg(args, 2), arg(args, 3), arg(args, 4));
            case "if" -> arg(args, 0) == 1.0 ? arg(args, 1) : arg(args, 2);
            case "log10" -> Math.log10(arg(args, 0));
            case "cbrt" -> Math.cbrt(arg(args, 0));
            case "sinh" -> Math.sinh(arg(args, 0));
            case "cosh" -> Math.cosh(arg(args, 0));
            case "tanh" -> Math.tanh(arg(args, 0));
            case "expm1" -> Math.expm1(arg(args, 0));
            case "hypot" -> Math.hypot(arg(args, 0), arg(args, 1));
            case "logn" -> Math.log(arg(args, 1)) / Math.log(arg(args, 0));
            case "root" -> Math.pow(arg(args, 0), 1.0 / arg(args, 1));
            case "rotlerp" -> lerpAngle(arg(args, 0), arg(args, 1), arg(args, 2));
            case "wrapto180" -> wrapAngleTo180(arg(args, 0));
            default -> throw new IllegalArgumentException("Unknown FSK function: " + name);
        };
    }

    private static double arg(double[] args, int index) {
        return index < args.length ? args[index] : 0.0;
    }
}
