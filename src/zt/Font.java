package zt;

/** 5x7 letters for the badge. */
final class Font {
    static int[] glyph(char c) {
        switch (c) {
            case 'A': return new int[]{14,17,17,31,17,17,17};
            case 'G': return new int[]{14,17,16,23,17,17,15};
            case 'V': return new int[]{17,17,17,17,17,10,4};
            case 'W': return new int[]{17,17,17,21,21,27,17};
            case 'Z': return new int[]{31,1,2,4,8,16,31};
            case '-': return new int[]{0,0,0,14,0,0,0};
            case 'S': return new int[]{15,16,16,14,1,1,30};
            case 'I': return new int[]{31,4,4,4,4,4,31};
            case 'T': return new int[]{31,4,4,4,4,4,4};
            case 'E': return new int[]{31,16,16,30,16,16,31};
            case 'L': return new int[]{16,16,16,16,16,16,31};
            case 'M': return new int[]{17,27,21,21,17,17,17};
            case 'R': return new int[]{30,17,17,30,20,18,17};
            case 'Y': return new int[]{17,17,10,4,4,4,4};
            case 'B': return new int[]{30,17,17,30,17,17,30};
            case 'O': return new int[]{14,17,17,17,17,17,14};
            case 'C': return new int[]{14,17,16,16,16,17,14};
            case 'K': return new int[]{17,18,20,24,20,18,17};
            case 'D': return new int[]{30,17,17,17,17,17,30};
            case 'N': return new int[]{17,25,21,21,19,17,17};
            case ' ': return new int[]{0,0,0,0,0,0,0};
            default: return new int[7];
        }
    }
}
