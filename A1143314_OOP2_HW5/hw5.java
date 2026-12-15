// hw5：延伸挑戰① 下注籌碼（Ch18 第 44 頁、W13 第 71～92 頁）
// 每位玩家 100 枚籌碼，擲骰前選下注金額，贏了加、輸了扣、平手不變，輸光就結束
// 協定：ROLL 20 → 3,5,2,4,WIN,120（玩家兩顆, 莊家兩顆, 結果, 剩餘籌碼）；下注不合規則 → ERROR 原因
// 執行方式：
//   java hw5 server         只啟動伺服器
//   java hw5                開啟遊戲視窗，連到本機；本機還沒有伺服器時會自動先啟動一個
//   java hw5 192.168.x.x    開啟遊戲視窗，連到別台電腦的伺服器
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.text.ParseException;
import java.util.Random;
import javax.swing.*;

public class hw5 extends JFrame {
    // ---------- 客戶端：Swing 視窗 ----------
    private final DicePanel[] dice = new DicePanel[4];   // 0,1 玩家；2,3 莊家
    private final JLabel lblMsg = new JLabel("按「擲骰子」開始", JLabel.CENTER);
    private final JLabel lblScore = new JLabel("勝0 敗0 和0", JLabel.CENTER);
    private final JLabel lblChips = new JLabel("", JLabel.CENTER);
    private final SpinnerNumberModel betModel;    // 下注金額：最少 1，最多不超過手上的籌碼
    private final JSpinner spnBet;
    private final JButton btnRoll = new JButton("擲骰子");
    private int win, lose, tie;
    private final BufferedReader in;
    private final PrintWriter out;

    public hw5(String host, GameConfig cfg) throws IOException {
        super("網路骰子對戰：下注籌碼");
        Socket s = new Socket();
        s.connect(new InetSocketAddress(host, cfg.port), 3000);   // 連上伺服器，最多等 3 秒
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

        betModel = new SpinnerNumberModel(Math.min(10, cfg.startChips), 1, cfg.startChips, 10);
        spnBet = new JSpinner(betModel);
        // 輸入不合規則時保留原文字，不要自動改回舊金額，才能在 roll() 提醒玩家
        ((JSpinner.DefaultEditor) spnBet.getEditor()).getTextField()
                .setFocusLostBehavior(JFormattedTextField.COMMIT);
        JPanel betRow = new JPanel();
        betRow.add(new JLabel("下注："));
        betRow.add(spnBet);
        lblChips.setText("籌碼 " + cfg.startChips);

        // 下方五列：訊息、戰績、籌碼、下注、按鈕
        lblMsg.setFont(new Font(Font.DIALOG, Font.BOLD, 20));
        JPanel bottom = new JPanel(new GridLayout(5, 1, 5, 5));
        bottom.setBorder(BorderFactory.createEmptyBorder(0, 15, 15, 15));
        bottom.add(lblMsg);
        bottom.add(lblScore);
        bottom.add(lblChips);
        bottom.add(betRow);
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

    // 送出 ROLL 下注金額，在背景等伺服器回應，畫面才不會卡住
    private void roll() {
        try {
            spnBet.commitEdit();                  // 先把打字輸入的金額存進 JSpinner，不然會拿到舊的金額
        } catch (ParseException e) {
            lblMsg.setText("下注金額必須是 1～" + betModel.getMaximum());
            return;
        }
        int bet = betModel.getNumber().intValue();
        btnRoll.setEnabled(false);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                out.println("ROLL " + bet);
                return in.readLine();
            }

            @Override
            protected void done() {
                try {
                    String reply = get();
                    if (reply.startsWith("ERROR ")) {     // 下注被伺服器拒絕，可以改金額再試
                        lblMsg.setText(reply.substring(6));
                        btnRoll.setEnabled(true);
                    } else {
                        animate(reply.split(","));
                    }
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

    // 顯示伺服器給的真正結果，例: 3,5,2,4,WIN,120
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
        updateChips(Integer.parseInt(r[5]));
    }

    // 更新籌碼，並把下注上限改成剩下的籌碼
    private void updateChips(int chips) {
        lblChips.setText("籌碼 " + chips);
        if (chips == 0) {
            lblMsg.setText(lblMsg.getText() + "，籌碼輸光");   // 保留最後一局的比分
            spnBet.setEnabled(false);
            btnRoll.setText("遊戲結束");
            return;
        }
        betModel.setMaximum(chips);
        if (betModel.getNumber().intValue() > chips) {
            betModel.setValue(chips);
        }
        btnRoll.setEnabled(true);
    }

    // ---------- 伺服器 ----------
    static void runServer(ServerSocket svs, GameConfig cfg) throws IOException {
        System.out.println("骰子伺服器啟動，等候玩家連線...");
        while (true) {
            Socket s = svs.accept();              // 等候玩家連線
            System.out.println("玩家加入: " + s.getInetAddress());
            new Thread(() -> serve(s, cfg)).start();   // 一位玩家一條執行緒
        }
    }

    // 設定從參數傳進來，測試時可以換成別的設定（W13 第 83 頁）
    static void serve(Socket s, GameConfig cfg) {
        Random rnd = new Random();
        int chips = cfg.startChips;               // 區域變數：每位玩家（每條執行緒）各有一份，不會互相影響
        try (BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), "UTF-8"), true)) {
            String cmd;
            while (chips > 0 && (cmd = in.readLine()) != null) {   // 讀取玩家指令，輸光就結束
                if (cmd.startsWith("ROLL ")) {
                    int bet = parseBet(cmd.substring(5));
                    if (bet < 1 || bet > chips) {          // 伺服器自己檢查，不能只相信客戶端
                        out.println("ERROR 下注金額必須是 1～" + chips);
                        continue;
                    }
                    int p1 = roll(rnd), p2 = roll(rnd);    // 玩家兩顆
                    int d1 = roll(rnd), d2 = roll(rnd);    // 莊家兩顆
                    String result = judge(p1 + p2, d1 + d2);
                    chips += payout(result, bet);
                    out.println(p1 + "," + p2 + "," + d1 + "," + d2 + "," + result + "," + chips);
                } else if (cmd.equals("BYE")) {
                    break;
                } else {
                    out.println("ERROR 未知指令，格式是 ROLL 下注金額");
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

    static int payout(String result, int bet) {   // 贏拿回一倍下注金額、輸扣掉、平手不變
        return result.equals("WIN") ? bet : result.equals("LOSE") ? -bet : 0;
    }

    static int parseBet(String text) {            // 不是整數就當成 0，由 serve() 拒絕
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ---------- 主程式 ----------
    public static void main(String[] args) throws IOException {
        GameConfig cfg = GameConfig.getInstance();   // 全程式只有這裡呼叫，其他地方都用參數傳（W13 第 84 頁）
        if (args.length > 0 && args[0].equals("server")) {
            runServer(new ServerSocket(cfg.port), cfg);
            return;
        }
        if (args.length == 0) {
            startLocalServer(cfg);
        }
        String host = (args.length > 0) ? args[0] : "127.0.0.1";
        SwingUtilities.invokeLater(() -> {
            try {
                new hw5(host, cfg).setVisible(true);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(null, "無法連線到 " + host + "，請確認伺服器已啟動、IP 正確，且防火牆允許埠號 " + cfg.port);
            }
        });
    }

    // 在背景啟動本機伺服器；埠號已被使用代表伺服器已經開著，直接連過去就好
    private static void startLocalServer(GameConfig cfg) {
        try {
            ServerSocket svs = new ServerSocket(cfg.port);
            Thread t = new Thread(() -> {
                try {
                    runServer(svs, cfg);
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

// 遊戲設定：Singleton（holder idiom，W13 第 75 頁）
// 只放不會變的設定；籌碼會變，而且每位玩家不同，所以不放在這裡（W13 第 85 頁）
final class GameConfig {
    final int port;
    final int startChips;

    private GameConfig() {                        // 正式設定
        this(2525, 100);
    }

    GameConfig(int port, int startChips) {        // 給測試用的設定
        this.port = port;
        this.startChips = startChips;
    }

    private static class Holder {                 // 第一次用到才載入，由 JVM 保證只建立一次
        static final GameConfig INSTANCE = new GameConfig();
    }

    static GameConfig getInstance() {
        return Holder.INSTANCE;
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
