import javax.swing.*;
import java.awt.*;

// hw4：回家作業「我的小房子」（GUI_Draw_2 第 29～30 頁），畫布 500×400
public class hw4 extends JPanel {

    private static final int GROUND_Y = 280;      // 天空和草地的交界

    public hw4() {
        setPreferredSize(new Dimension(500, 400));
    }

    // 先畫的在下面、後畫的蓋在上面，所以順序是由遠到近
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;           // 開啟反鋸齒，斜線和圓形邊緣比較平滑
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        drawBackground(g);
        drawSun(g, 80, 75, 32);
        drawCloud(g, 330, 40);
        drawHouse(g);
        drawWindow(g, 210, 235, 40);
        drawWindow(g, 330, 235, 40);
        drawDoor(g);
        drawSignature(g);
    }

    // 天空與草地：fillRect
    private void drawBackground(Graphics g) {
        g.setColor(new Color(135, 206, 235));     // 天藍色
        g.fillRect(0, 0, 500, GROUND_Y);
        g.setColor(new Color(76, 175, 80));       // 綠色
        g.fillRect(0, GROUND_Y, 500, 400 - GROUND_Y);
    }

    // 太陽：fillOval 畫正圓，for 迴圈 + cos/sin 畫 12 條光芒。(cx, cy) 是圓心，r 是半徑
    private void drawSun(Graphics g, int cx, int cy, int r) {
        g.setColor(Color.YELLOW);
        g.fillOval(cx - r, cy - r, r * 2, r * 2);   // fillOval 要的是左上角，所以減掉半徑
        g.setColor(new Color(255, 140, 0));       // 光芒用橘色，在天藍色上才看得清楚
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(i * 30);      // 360 度 ÷ 12 條 = 每 30 度一條
            // 用 Math.round 四捨五入；直接轉 (int) 會捨去小數，左右兩邊的光芒會差 1 像素
            int x1 = (int) Math.round(cx + (r + 8) * Math.cos(a));
            int y1 = (int) Math.round(cy + (r + 8) * Math.sin(a));
            int x2 = (int) Math.round(cx + (r + 24) * Math.cos(a));
            int y2 = (int) Math.round(cy + (r + 24) * Math.sin(a));
            g.drawLine(x1, y1, x2, y2);
        }
    }

    // 雲朵：4 個互相重疊的白色 fillOval。(x, y) 是整朵雲的左上角
    private void drawCloud(Graphics g, int x, int y) {
        g.setColor(Color.WHITE);
        g.fillOval(x, y + 20, 60, 35);
        g.fillOval(x + 25, y, 55, 50);
        g.fillOval(x + 60, y + 8, 50, 45);
        g.fillOval(x + 80, y + 22, 55, 33);
    }

    // 房屋主體：fillRect + drawRect；屋頂：只用 3 條 drawLine
    private void drawHouse(Graphics g) {
        g.setColor(new Color(255, 228, 181));     // 米色牆
        g.fillRect(190, 210, 200, 130);
        g.setColor(Color.BLACK);
        g.drawRect(190, 210, 200, 130);

        g.setColor(Color.RED);
        g.drawLine(170, 210, 290, 120);           // 左斜邊
        g.drawLine(290, 120, 410, 210);           // 右斜邊
        g.drawLine(170, 210, 410, 210);           // 底邊
    }

    // 窗戶：fillRect + drawRect，再用 2 條 drawLine 畫十字窗框
    private void drawWindow(Graphics g, int x, int y, int size) {
        g.setColor(Color.WHITE);
        g.fillRect(x, y, size, size);
        g.setColor(Color.BLACK);
        g.drawRect(x, y, size, size);
        g.drawLine(x + size / 2, y, x + size / 2, y + size);
        g.drawLine(x, y + size / 2, x + size, y + size / 2);
    }

    // 門：fillRoundRect；門把：小的 fillOval
    private void drawDoor(Graphics g) {
        g.setColor(new Color(139, 69, 19));       // 咖啡色
        g.fillRoundRect(265, 265, 50, 75, 15, 15);
        g.setColor(Color.YELLOW);
        g.fillOval(300, 302, 8, 8);
    }

    // 簽名：drawString 的 (x, y) 是文字左下角，不是左上角
    private void drawSignature(Graphics g) {
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        g.drawString("A1143314 溫子葳", 375, 385);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("我的小房子");
            frame.add(new hw4());
            frame.setResizable(false);            // 座標是固定的，放大視窗只會多出空白，所以不給調整
            frame.pack();                         // 讓畫布剛好是 500×400，視窗再加上標題列和邊框
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
