package io.github.profetgit.letitsnow.legacy;

//? if <26.1 {
/*public final class ARGB {
    public static int color(int alpha, int red, int green, int blue) {
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    public static int color(int alpha, int rgb) {
        return alpha << 24 | rgb & 0xFFFFFF;
    }

    public static int colorFromFloat(float alpha, float red, float green, float blue) {
        return color(channel(alpha), channel(red), channel(green), channel(blue));
    }

    private static int channel(float v) {
        return (int) Math.floor(v * 255);
    }

    public static int alpha(int c) {
        return c >>> 24;
    }

    public static int red(int c) {
        return c >> 16 & 255;
    }

    public static int green(int c) {
        return c >> 8 & 255;
    }

    public static int blue(int c) {
        return c & 255;
    }
}
*///?}
