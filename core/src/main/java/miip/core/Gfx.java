package miip.core;

/** Sürüme özgü çizim: yalnızca dikdörtgen ve yazı. */
public interface Gfx {
    void rect(int x1, int y1, int x2, int y2, int argb);
    void text(String s, int x, int y, int argb);
    int textWidth(String s);
}
