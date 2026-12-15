// hw3：網路骰子對戰（Ch18 18.4 綜合實作）
// 執行方式：
//   java hw3 server         只啟動伺服器
//   java hw3                開啟遊戲視窗，連到本機；本機還沒有伺服器時會自動先啟動一個
//   java hw3 192.168.x.x    開啟遊戲視窗，連到別台電腦的伺服器
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.Random;
import javax.swing.*;

public class hw3 extends JFrame {
    static final int PORT = 2525;                 // 伺服器和客戶端共用同一個埠號

    // ---------- 客戶端：Swing 視窗 ----------
    private final DicePanel[] dice = new DicePanel[4];   // 0,1 玩家；2,3 莊家
    private final JLabel lblMsg = new JLabel("按「擲骰子」開始", JLabel.CENTER);
    private final JLabel lblScore = new JLabel("勝0 敗0 和0", JLabel.CENTER);
    private final JButton btnRoll = new JButton("擲骰子");
    private int win, lose, tie;
    private final BufferedReader in;
    private final PrintWriter out;

    public hw3(String host) throws IOException {
        super("網路骰子對戰");
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, PORT), 3000);   // 連上伺服器，最多等 3 秒
        in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
        out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true);   // 自動 flush

        // 上方兩列：標籤 + 兩顆骰子
        JPanel board = new JPanel(new GridLayout(2, 3, 12, 12));
        board.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        Color blue = new Color(30, 110, 200);
        Color red = new Color(210, 60, 50);
        board.add(new JLabel("玩家", JLabel.CENTER));
        board.add(dice[0] = new DicePanel(blue));
        board.add(dice[1] = new DicePanel(blue));
        board.add(new JLabel("莊家", JLabel.CENTER));
        board.add(dice[2] = new DicePanel(red));
        board.add(dice[3] = new DicePanel(red));

        // 下方三列：訊息、戰績、按鈕
        lblMsg.setFont(new Font(Font.DIALOG, Font.BOLD, 20));
        JPanel bottom = new JPanel(new GridLayout(3, 1, 5, 5));
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 15, 15, 15));
        bottom.add(lblMsg);
        bottom.add(lblScore);
        bottom.add(btnRoll);
        add(board, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        btnRoll.addActionListener(e -> roll());
        addWindowListener(new WindowAdapter() {   // 關窗時通知伺服器
            @Override
            public void windowClosing(WindowEvent e) {
                out.println("BYE");
            }
        });
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        pack();
        setLocationRelativeTo(null);
    }

    // 送出 ROLL，在背景等伺服器回應，畫面才不會卡住
    private void roll() {
        btnRoll.setEnabled(false);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                out.println("ROLL");
                return in.readLine();
            }

            @Override
            protected void done() {
                try {
                    animate(get().split(","));
                } catch (Exception ex) {
                    lblMsg.setText("與伺服器的連線中斷");
                    btnRoll.setText("請重新開啟程式");   // 已經不能再擲，按鈕保持停用
                }
            }
        }.execute();
    }

    // 骰子滾動動畫：每 60 毫秒亂換一次點數，12 次後停下
    private void animate(String[] r) {
        int[] tick = {0};
        Timer t = new Timer(60, e -> {
            for (DicePanel d : dice) {
                d.setValue((int) (Math.random() * 6) + 1);
            }
            if (++tick[0] == 12) {
                ((Timer) e.getSource()).stop();
                showResult(r);
            }
        });
        t.start();
    }

    // 顯示伺服器給的真正結果，例: 3,5,2,4,WIN
    private void showResult(String[] r) {
        for (int i = 0; i < 4; i++) {
            dice[i].setValue(Integer.parseInt(r[i]));
        }
        int p = dice[0].getValue() + dice[1].getValue();
        int d = dice[2].getValue() + dice[3].getValue();
        String msg;
        if (r[4].equals("WIN")) {
            win++;
            msg = "你贏了！";
        } else if (r[4].equals("LOSE")) {
            lose++;
            msg = "莊家贏！";
        } else {
            tie++;
            msg = "平手！";
        }
        lblMsg.setText(msg + " " + p + " : " + d);
        lblScore.setText("勝" + win + " 敗" + lose + " 和" + tie);
        btnRoll.setEnabled(true);
    }

    // ---------- 伺服器 ----------
    static void runServer(ServerSocket svs) throws IOException {
        System.out.println("骰子伺服器啟動，等候玩家連線...");
        while (true) {
            Socket s = svs.accept();              // 等候玩家連線
            System.out.println("玩家加入: " + s.getInetAddress());
            new Thread(() -> serve(s)).start();   // 一位玩家一條執行緒
        }
    }

    static void serve(Socket s) {
        Random rnd = new Random();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true)) {
            String cmd;
            while ((cmd = in.readLine()) != null) {        // 讀取玩家指令
                if (cmd.equals("ROLL")) {
                    int p1 = roll(rnd), p2 = roll(rnd);    // 玩家兩顆
                    int d1 = roll(rnd), d2 = roll(rnd);    // 莊家兩顆
                    out.println(p1 + "," + p2 + "," + d1 + "," + d2 + "," + judge(p1 + p2, d1 + d2));
                } else if (cmd.equals("BYE")) {
                    break;
                }
            }
        } catch (IOException e) {
            System.out.println("連線中斷: " + e.getMessage());
        }
        System.out.println("玩家離開");
    }

    static int roll(Random rnd) {
        return rnd.nextInt(6) + 1;                // 1~6 點
    }

    static String judge(int p, int d) {           // 總和大的贏，相同為平手
        return (p > d) ? "WIN" : (p < d) ? "LOSE" : "TIE";
    }

    // ---------- 主程式 ----------
    public static void main(String[] args) throws IOException {
        if (args.length > 0 && args[0].equals("server")) {
            runServer(new ServerSocket(PORT));
            return;
        }
        if (args.length == 0) {
            startLocalServer();
        }
        String host = (args.length > 0) ? args[0] : "127.0.0.1";
        SwingUtilities.invokeLater(() -> {
            try {
                new hw3(host).setVisible(true);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "無法連線到 " + host + "，請確認伺服器已啟動、IP 正確，且防火牆允許埠號 " + PORT);
            }
        });
    }

    // 在背景啟動本機伺服器；埠號已被使用代表伺服器已經開著，直接連過去就好
    private static void startLocalServer() {
        try {
            ServerSocket svs = new ServerSocket(PORT);
            Thread t = new Thread(() -> {
                try {
                    runServer(svs);
                } catch (IOException e) {
                    System.out.println("伺服器停止: " + e.getMessage());
                }
            });
            t.setDaemon(true);
            t.start();
        } catch (IOException e) {
            System.out.println("本機已有伺服器，直接連線");
        }
    }
}

// 骰子面板：用 Graphics2D 畫出 1~6 點
class DicePanel extends JPanel {
    private int value = 1;
    private final Color color;

    DicePanel(Color color) {
        this.color = color;
        setPreferredSize(new Dimension(90, 90));
    }

    void setValue(int v) {                        // 改點數後重畫
        value = v;
        repaint();
    }

    int getValue() {
        return value;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth() - 10, h = getHeight() - 10;
        g2.setColor(Color.WHITE);
        g2.fillRoundRect(5, 5, w, h, 20, 20);
        g2.setColor(color);
        g2.setStroke(new BasicStroke(3));
        g2.drawRoundRect(5, 5, w, h, 20, 20);

        int L = 5 + w / 4, M = 5 + w / 2, R = 5 + w * 3 / 4;   // 左中右
        int T = 5 + h / 4, C = 5 + h / 2, B = 5 + h * 3 / 4;   // 上中下
        int[][][] pips = {
            {},
            {{M, C}},
            {{L, T}, {R, B}},
            {{L, T}, {M, C}, {R, B}},
            {{L, T}, {R, T}, {L, B}, {R, B}},
            {{L, T}, {R, T}, {M, C}, {L, B}, {R, B}},
            {{L, T}, {R, T}, {L, C}, {R, C}, {L, B}, {R, B}}
        };
        int rad = w / 10;
        for (int[] p : pips[value]) {
            g2.fillOval(p[0] - rad, p[1] - rad, rad * 2, rad * 2);
        }
    }
}
