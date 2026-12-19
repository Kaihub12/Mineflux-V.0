package br.com.mineflux.core;

/** Coordenadas lógicas do Guia. As mesmas áreas são usadas para desenhar e interagir. */
public final class GuideLayout {
    public static final int LINE_HEIGHT = 11;
    private static final int MARGIN = 7;

    public record Rect(int x, int y, int width, int height) {
        public int right() { return x + width; }
        public int bottom() { return y + height; }
        public int centerX() { return x + width / 2; }
    }

    public record Footer(Rect previous, Rect next, Rect done, Rect action, int counterX, int counterY) {}

    public record Help(Rect frame, boolean prepare, boolean action, boolean compact) {
        public Rect tab(int index) { return grid(frame, 2, index, 5, 16, 4); }
        public int auxiliaryCount() { return (prepare ? 3 : 0) + (compact && action ? 1 : 0); }
        public Rect auxiliary(int index) { return grid(frame, auxiliaryCount(), index, 27, 15, 3); }
        public int textX() { return frame.x() + MARGIN + 2; }
        public int textY() { return frame.y() + (auxiliaryCount() > 0 ? 45 : 28); }
        public int textWidth() { return Math.max(1, frame.width() - 2 * (MARGIN + 2)); }
        public int pageSize() {
            return Math.max(1, (footer().previous().y() - 2 - textY() + 2) / LINE_HEIGHT);
        }
        public Footer footer() { return GuideLayout.footer(frame, action && !compact); }
    }

    public record Menu(Rect frame, int columns, int rows, boolean shortHeader) {
        public int slots() { return columns * rows; }
        public int routesY() { return frame.y() + 19; }
        public int routesLines() { return shortHeader ? 1 : 2; }
        public Rect item(int index) {
            return grid(frame, columns, index % columns,
                    (shortHeader ? 34 : 46) + 22 * (index / columns), 18, 4);
        }
        public Footer footer() { return GuideLayout.footer(frame, false); }
    }

    public static Help help(int w, int h, boolean prepare, boolean action) {
        var frame = frame(w, h, 430, 280);
        return new Help(frame, prepare, action, frame.width() < 230);
    }

    public static Menu menu(int w, int h) {
        var frame = frame(w, h, 440, 250);
        boolean shortHeader = frame.height() < 105;
        int available = frame.height() - 23 - (shortHeader ? 34 : 46);
        int rows = Math.max(1, (available + 4) / 22);
        return new Menu(frame, frame.width() >= 310 ? 3 : 2, rows, shortHeader);
    }

    public static int pages(int items, int pageSize) { return 1 + (Math.max(1, items) - 1) / pageSize; }
    public static int page(int desired, int items, int pageSize) { return Math.clamp(desired, 0, pages(items, pageSize) - 1); }

    private static Rect frame(int width, int height, int maxWidth, int maxHeight) {
        int w = Math.max(1, Math.min(maxWidth, width - 12));
        int h = Math.max(1, Math.min(maxHeight, height - 12));
        return new Rect((width - w) / 2, (height - h) / 2, w, h);
    }

    private static Rect grid(Rect bounds, int columns, int index, int y, int h, int gap) {
        int space = Math.max(columns, bounds.width() - 2 * MARGIN - (columns - 1) * gap);
        int start = space * index / columns;
        int end = space * (index + 1) / columns;
        return new Rect(bounds.x() + MARGIN + gap * index + start, bounds.y() + y, end - start, h);
    }

    private static Footer footer(Rect frame, boolean withAction) {
        int left = frame.x() + MARGIN, y = frame.bottom() - 21;
        var previous = new Rect(left, y, 15, 15);
        var next = new Rect(left + 18, y, 15, 15);
        int doneWidth = frame.width() < 160 ? 35 : 62;
        var done = new Rect(frame.right() - MARGIN - doneWidth, y, doneWidth, 15);
        int actionWidth = Math.min(116, done.x() - left - 81);
        var action = withAction ? new Rect(done.x() - 4 - actionWidth, y, actionWidth, 15) : null;
        return new Footer(previous, next, done, action, left + 37, y + 4);
    }

    private GuideLayout() {}
}
