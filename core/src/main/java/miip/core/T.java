package miip.core;

/** İki dilli metinler: oyun Türkçe ise Türkçe, değilse İngilizce. */
final class T {
    static volatile boolean turkish = true;

    private T() {}

    static String t(String tr, String en) {
        return turkish ? tr : en;
    }
}
