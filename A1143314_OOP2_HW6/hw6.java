// hw6：延伸挑戰② 豹子規則（Ch18 第 44 頁、W13 第 37～54 頁）
// 兩顆點數相同稱為「豹子」，直接勝過非豹子；兩邊都是豹子再比點數
// 協定：ROLL → 3,3,5,6,WIN,豹子優先（玩家兩顆, 莊家兩顆, 結果, 伺服器使用的規則）
// 執行方式：
//   java hw6 test           不開伺服器，直接用幾組骰子測試三種規則
//   java hw6 server         只啟動伺服器，使用豹子規則
//   java hw6 server SIMPLE  啟動伺服器並指定規則：SIMPLE、LEOPARD、HIGHEST
//   java hw6                開啟遊戲視窗，連到本機；本機還沒有伺服器時會自動先啟動一個
//   java hw6 192.168.x.x    開啟遊戲視窗，連到別台電腦的伺服器
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.Arrays;
import java.util.Random;
import javax.swing.*;

public class hw6 extends JFrame {
    static final int PORT = 2525;                 // 伺服器和客戶端共用同一個埠號

    // ---------- 客戶端：Swing 視窗 ----------
    private final DicePanel[] dice = new DicePanel[4];   // 0,1 玩家；2,3 莊家
    private final JLabel lblPlayer = new JLabel("玩家", JLabel.CENTER);
    private final JLabel lblDealer = new JLabel("莊家", JLabel.CENTER);
    private final JLabel lblRule = new JLabel("規則由伺服器決定", JLabel.CENTER);
    private final JLabel lblMsg = new JLabel("按「擲骰子」開始", JLabel.CENTER);
    private final JLabel lblScore = new JLabel("勝0 敗0 和0", JLabel.CENTER);
    private final JButton btnRoll = new JButton("擲骰子");
    private int win, lose, tie;
    private final BufferedReader in;
    private final PrintWriter out;

    public hw6(String host) throws IOException {
        super("網路骰子對戰：豹子規則");
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, PORT), 3000);   // 連上伺服器，最多等 3 秒
        in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
        out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true);   // 自動 flush

        // 上方兩列：標籤 + 兩顆骰子
        JPanel board = new JPanel(new GridLayout(2, 3, 12, 12));
        board.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));
        Color blue = new Color(30, 110, 200);
        Color red = new Color(210, 60, 50);
        board.add(lblPlayer);
        board.add(dice[0] = new DicePanel(blue));
        board.add(dice[1] = new DicePanel(blue));
        board.add(lblDealer);
        board.add(dice[2] = new DicePanel(red));
        board.add(dice[3] = new DicePanel(red));

        // 下方四列：訊息、規則、戰績、按鈕
        lblMsg.setFont(new Font(Font.DIALOG, Font.BOLD, 20));
        JPanel bottom = new JPanel(new GridLayout(4, 1, 5, 5));
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 15, 15, 15));
        bottom.add(lblMsg);
        bottom.add(lblRule);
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
                    String[] r = get().split(",");
                    if (r.length != 6) {          // 例如連到還沒關掉的 hw3 伺服器，那裡沒有豹子規則
                        lblMsg.setText("伺服器版本不符");
                        lblRule.setText("請先關閉其他作業的視窗");
                        btnRoll.setText("請重新開啟程式");
                        return;
                    }
                    animate(r);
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

    // 顯示伺服器給的真正結果，例: 3,3,5,6,WIN,豹子優先
    private void showResult(String[] r) {
        for (int i = 0; i < 4; i++) {
            dice[i].setValue(Integer.parseInt(r[i]));
        }
        int p = dice[0].getValue() + dice[1].getValue();
        int d = dice[2].getValue() + dice[3].getValue();
        // 標出豹子和規則，玩家才看得懂為什麼 6 點會贏 11 點
        lblPlayer.setText(r[0].equals(r[1]) ? "玩家（豹子）" : "玩家");
        lblDealer.setText(r[2].equals(r[3]) ? "莊家（豹子）" : "莊家");
        lblRule.setText("規則：" + r[5]);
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
    static void runServer(ServerSocket svs, Rule rule) throws IOException {
        System.out.println("骰子伺服器啟動（規則：" + rule.label + "），等候玩家連線...");
        while (true) {
            Socket s = svs.accept();              // 等候玩家連線
            System.out.println("玩家加入: " + s.getInetAddress());
            new Thread(() -> serve(s, rule)).start();   // 一位玩家一條執行緒
        }
    }

    static void serve(Socket s, Rule rule) {
        Random rnd = new Random();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true)) {
            String cmd;
            while ((cmd = in.readLine()) != null) {        // 讀取玩家指令
                if (cmd.equals("ROLL")) {
                    int p1 = roll(rnd), p2 = roll(rnd);    // 玩家兩顆
                    int d1 = roll(rnd), d2 = roll(rnd);    // 莊家兩顆
                    String result = rule.judge(p1, p2, d1, d2);   // 換規則只要換一個 enum 值
                    out.println(p1 + "," + p2 + "," + d1 + "," + d2 + "," + result + "," + rule.label);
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

    // ---------- 主程式 ----------
    public static void main(String[] args) throws IOException {
        if (args.length > 0 && args[0].equals("test")) {
            testRules();
            return;
        }
        if (args.length > 0 && args[0].equals("server")) {
            Rule rule = Rule.LEOPARD;
            if (args.length > 1) {
                try {
                    rule = Rule.valueOf(args[1].toUpperCase());
                } catch (IllegalArgumentException e) {
                    System.out.println("沒有這個規則，可以用：" + Arrays.toString(Rule.values()));
                    return;
                }
            }
            runServer(new ServerSocket(PORT), rule);
            return;
        }
        if (args.length == 0) {
            startLocalServer();
        }
        String host = (args.length > 0) ? args[0] : "127.0.0.1";
        SwingUtilities.invokeLater(() -> {
            try {
                new hw6(host).setVisible(true);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "無法連線到 " + host + "，請確認伺服器已啟動、IP 正確，且防火牆允許埠號 " + PORT);
            }
        });
    }

    // 判定和網路分開之後，直接餵四個數字就能測，不用一直擲到剛好出現豹子
    private static void testRules() {
        int[][] cases = {{3, 3, 5, 6}, {2, 5, 4, 4}, {2, 2, 5, 5}, {5, 5, 2, 2}, {4, 4, 4, 4}, {3, 5, 2, 4}};
        for (int[] c : cases) {
            System.out.println("玩家 " + c[0] + "," + c[1] + " vs 莊家 " + c[2] + "," + c[3]);
            for (Rule rule : Rule.values()) {
                System.out.print("  " + rule.label + "=" + rule.judge(c[0], c[1], c[2], c[3]));
            }
            System.out.println();
        }
    }

    // 在背景啟動本機伺服器；埠號已被使用代表伺服器已經開著，直接連過去就好
    private static void startLocalServer() {
        try {
            ServerSocket svs = new ServerSocket(PORT);
            Thread t = new Thread(() -> {
                try {
                    runServer(svs, Rule.LEOPARD);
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

// 勝負規則（Strategy）：四個點數進去，WIN / LOSE / TIE 出來，裡面沒有 Socket 也沒有 Swing
interface WinRule {
    String judge(int p1, int p2, int d1, int d2);
}

// 每種規則是一個 lambda，各管各的；要加新規則只要多一個 enum 值，不用改 serve()
enum Rule {
    SIMPLE("比總和", (p1, p2, d1, d2) -> compare(p1 + p2, d1 + d2)),

    LEOPARD("豹子優先", (p1, p2, d1, d2) -> {
        boolean pL = (p1 == p2), dL = (d1 == d2);
        if (pL && !dL) return "WIN";
        if (!pL && dL) return "LOSE";
        return compare(p1 + p2, d1 + d2);         // 兩邊都是豹子、或都不是，就比點數
    }),

    HIGHEST("比單顆最大", (p1, p2, d1, d2) -> compare(Math.max(p1, p2), Math.max(d1, d2)));

    final String label;
    private final WinRule rule;

    Rule(String label, WinRule rule) {
        this.label = label;
        this.rule = rule;
    }

    String judge(int p1, int p2, int d1, int d2) {
        return rule.judge(p1, p2, d1, d2);
    }

    private static String compare(int p, int d) {
        return (p > d) ? "WIN" : (p < d) ? "LOSE" : "TIE";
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
