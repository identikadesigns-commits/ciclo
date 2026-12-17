package com.ciclo.app;

/** Generado por tools/gen.py: no editar a mano. */
final class Sprites {

    static String[] grid(String key, String expr, boolean blink) {
        switch (key + "_" + expr + (blink ? "_b" : "")) {
            case "fresita_feliz": return new String[]{"...ss..ss...", "....ssss....", "..oossssoo..", ".offffffffo.", "ofwffffffffo", "offeffffeffo", "offffeeffffo", ".ofdffffdfo.", "..offdfffo..", "...offffo...", "....oooo...."};
            case "fresita_feliz_b": return new String[]{"...ss..ss...", "....ssss....", "..oossssoo..", ".offffffffo.", "ofwffffffffo", "ofeeffffeefo", "offffeeffffo", ".ofdffffdfo.", "..offdfffo..", "...offffo...", "....oooo...."};
            case "fresita_mimos": return new String[]{"...ss..ss...", "....ssss....", "..oossssoo..", ".offffffffo.", "ofwffffffffo", "ofeeffffeefo", "ofbffeeffbfo", ".ofdffffdfo.", "..offdfffo..", "...offffo...", "....oooo...."};
            case "fresita_mimos_b": return new String[]{"...ss..ss...", "....ssss....", "..oossssoo..", ".offffffffo.", "ofwffffffffo", "ofeeffffeefo", "ofbffeeffbfo", ".ofdffffdfo.", "..offdfffo..", "...offffo...", "....oooo...."};
            case "fresita_sorpresa": return new String[]{"...ss..ss...", "....ssss....", "..oossssoo..", ".offffffffo.", "ofwffffffffo", "offeffffeffo", "offffeeffffo", ".ofdfeefdfo.", "..offdfffo..", "...offffo...", "....oooo...."};
            case "fresita_sorpresa_b": return new String[]{"...ss..ss...", "....ssss....", "..oossssoo..", ".offffffffo.", "ofwffffffffo", "ofeeffffeefo", "offffeeffffo", ".ofdfeefdfo.", "..offdfffo..", "...offffo...", "....oooo...."};
            case "lunita_feliz": return new String[]{"....oooo....", "..oowfffoo..", ".owwffffffo.", ".ofwffffdfo.", "offffffffffo", "offeffffeffo", "offffeeffffo", "offffffffffo", ".offffffdfo.", ".offffffffo.", "..ooffffoo..", "....oooo...."};
            case "lunita_feliz_b": return new String[]{"....oooo....", "..oowfffoo..", ".owwffffffo.", ".ofwffffdfo.", "offffffffffo", "ofeeffffeefo", "offffeeffffo", "offffffffffo", ".offffffdfo.", ".offffffffo.", "..ooffffoo..", "....oooo...."};
            case "lunita_mimos": return new String[]{"....oooo....", "..oowfffoo..", ".owwffffffo.", ".ofwffffdfo.", "offffffffffo", "ofeeffffeefo", "ofbffeeffbfo", "offffffffffo", ".offffffdfo.", ".offffffffo.", "..ooffffoo..", "....oooo...."};
            case "lunita_mimos_b": return new String[]{"....oooo....", "..oowfffoo..", ".owwffffffo.", ".ofwffffdfo.", "offffffffffo", "ofeeffffeefo", "ofbffeeffbfo", "offffffffffo", ".offffffdfo.", ".offffffffo.", "..ooffffoo..", "....oooo...."};
            case "lunita_sorpresa": return new String[]{"....oooo....", "..oowfffoo..", ".owwffffffo.", ".ofwffffdfo.", "offffffffffo", "offeffffeffo", "offffeeffffo", "offffeeffffo", ".offffffdfo.", ".offffffffo.", "..ooffffoo..", "....oooo...."};
            case "lunita_sorpresa_b": return new String[]{"....oooo....", "..oowfffoo..", ".owwffffffo.", ".ofwffffdfo.", "offffffffffo", "ofeeffffeefo", "offffeeffffo", "offffeeffffo", ".offffffdfo.", ".offffffffo.", "..ooffffoo..", "....oooo...."};
            case "michi_feliz": return new String[]{".o........o.", ".oo......oo.", ".osooooooso.", "offffffffffo", "offffffffffo", "offeffffeffo", "offffeeffffo", "offffffffffo", ".offffffffo.", "..oooooooo.."};
            case "michi_feliz_b": return new String[]{".o........o.", ".oo......oo.", ".osooooooso.", "offffffffffo", "offffffffffo", "ofeeffffeefo", "offffeeffffo", "offffffffffo", ".offffffffo.", "..oooooooo.."};
            case "michi_mimos": return new String[]{".o........o.", ".oo......oo.", ".osooooooso.", "offffffffffo", "offffffffffo", "ofeeffffeefo", "ofbffeeffbfo", "offffffffffo", ".offffffffo.", "..oooooooo.."};
            case "michi_mimos_b": return new String[]{".o........o.", ".oo......oo.", ".osooooooso.", "offffffffffo", "offffffffffo", "ofeeffffeefo", "ofbffeeffbfo", "offffffffffo", ".offffffffo.", "..oooooooo.."};
            case "michi_sorpresa": return new String[]{".o........o.", ".oo......oo.", ".osooooooso.", "offffffffffo", "offffffffffo", "offeffffeffo", "offffeeffffo", "offffeeffffo", ".offffffffo.", "..oooooooo.."};
            case "michi_sorpresa_b": return new String[]{".o........o.", ".oo......oo.", ".osooooooso.", "offffffffffo", "offffffffffo", "ofeeffffeefo", "offffeeffffo", "offffeeffffo", ".offffffffo.", "..oooooooo.."};
            default: return null;
        }
    }

    static int color(String key, char c) {
        switch (key) {
            case "fresita":
                switch (c) {
                    case 'o': return 0xFF7A2440;
                    case 'f': return 0xFFFF5C7A;
                    case 's': return 0xFF5DBB63;
                    case 'd': return 0xFFFFE08A;
                    case 'b': return 0xFFFF9FB2;
                    case 'w': return 0xFFFFFFFF;
                    case 'e': return 0xFF7A2440;
                    default: return 0;
                }
            case "lunita":
                switch (c) {
                    case 'o': return 0xFF1C1940;
                    case 'f': return 0xFFFFE9A8;
                    case 's': return 0xFFF2D27A;
                    case 'd': return 0xFFF2D27A;
                    case 'b': return 0xFFFFB6C8;
                    case 'w': return 0xFFFFFFFF;
                    case 'e': return 0xFF3A2F6B;
                    default: return 0;
                }
            case "michi":
                switch (c) {
                    case 'o': return 0xFF5B3A29;
                    case 'f': return 0xFFFFCF96;
                    case 's': return 0xFFF7A1B5;
                    case 'd': return 0xFFF7A1B5;
                    case 'b': return 0xFFF7A1B5;
                    case 'w': return 0xFFFFFFFF;
                    case 'e': return 0xFF5B3A29;
                    default: return 0;
                }
            default: return 0;
        }
    }
}
