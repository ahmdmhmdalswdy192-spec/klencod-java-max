package com.minhaj.app;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final String APP_VERSION = "1.2V";
    private static final int GOAL_SCORE = 200;
    private static final String PREFS_NAME = "domino_royal_prefs";
    private static final String KEY_PLAYER_SCORE = "player_score";
    private static final String KEY_BOT_SCORE = "bot_score";
    private static final String KEY_DIFFICULTY = "bot_difficulty";
    private static final String KEY_SOUND_ENABLED = "sound_enabled";

    private static final int ROYAL_DARK = 0xFF030B1C;
    private static final int GLASS_BG = 0xFF071533;
    private static final int GLASS_BORDER = 0xFF254E9E;
    private static final int GOLD = 0xFFFBBF24;

    private static final int BTN_BLUE = 0xFF1D4ED8;
    private static final int BTN_GREEN = 0xFF15803D;
    private static final int BTN_AMBER = 0xFFD97706;
    private static final int BTN_PURPLE = 0xFF6D28D9;
    private static final int BTN_RED = 0xFFDC2626;
    private static final int BTN_TEAL = 0xFF0F766E;

    private static final int TEXT_BRIGHT = 0xFFF8FAFC;
    private static final int TEXT_SOFT = 0xFF93C5FD;

    private final DominoGameEngine engine = new DominoGameEngine();
    private final Handler handler = new Handler();

    private boolean soundEnabled = true;

    private boolean playerTurn = true;
    private boolean roundOver = false;
    private int pendingTileIndex = -1;

    private int playerScore = 0;
    private int botScore = 0;

    private TextView tvScoreboard;
    private TextView tvStatus;
    private TextView tvVersion;
    private LinearLayout handContainer;
    private LinearLayout sideChoiceBar;
    private Button btnDrawOrPass;
    private Button btnDifficulty;
    private Button btnSound;
    private DominoBoardView boardView;

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            requestWindowFeature(Window.FEATURE_NO_TITLE);
            getWindow().setFlags(
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
            getWindow().setStatusBarColor(ROYAL_DARK);
            getWindow().setNavigationBarColor(ROYAL_DARK);
        } catch (Exception ignored) {
        }

        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } catch (Exception ignored) {
        }

        loadSavedStats();
        buildUi();
        startNewRound();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    // توليد صوت طقطقة كرت الضومنة ونغمات اللعبة برمجياً بدون ملفات خارجية
    private void playDominoSound(final int kind) {
        if (!soundEnabled) return;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    int sampleRate = 22050;
                    int durationMs = (kind == 4) ? 260 : 75;
                    int numSamples = (sampleRate * durationMs) / 1000;
                    short[] samples = new short[numSamples];

                    for (int i = 0; i < numSamples; i++) {
                        double t = (double) i / sampleRate;
                        double env = Math.exp(-t * ((kind == 1) ? 55.0 : 24.0));
                        double wave = 0.0;

                        if (kind == 1) {
                            // طقطقة كرت الضومنة على الطاولة (نقرة خشبية سريعة)
                            double f1 = 210.0 * Math.exp(-t * 18.0) + 95.0;
                            double f2 = 640.0 * Math.exp(-t * 25.0) + 320.0;
                            wave = 0.65 * Math.sin(2.0 * Math.PI * f1 * t)
                                    + 0.35 * Math.sin(2.0 * Math.PI * f2 * t);
                        } else if (kind == 2) {
                            // صوت سحب كرت أو تأكيد
                            double freq = 420.0 + (i * 220.0 / numSamples);
                            wave = Math.sin(2.0 * Math.PI * freq * t);
                        } else if (kind == 3) {
                            // صوت تمرير أو تنبيه منخفض
                            double freq = 240.0 - (i * 70.0 / numSamples);
                            wave = Math.sin(2.0 * Math.PI * freq * t);
                        } else {
                            // نغمة فوز الجولة
                            double freq = (i < numSamples / 2) ? 523.25 : 783.99;
                            wave = Math.sin(2.0 * Math.PI * freq * t);
                        }

                        double val = wave * env * 28000.0;
                        if (val > Short.MAX_VALUE) val = Short.MAX_VALUE;
                        if (val < Short.MIN_VALUE) val = Short.MIN_VALUE;
                        samples[i] = (short) val;
                    }

                    AudioTrack track = new AudioTrack(
                            AudioManager.STREAM_MUSIC,
                            sampleRate,
                            AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT,
                            samples.length * 2,
                            AudioTrack.MODE_STATIC
                    );
                    track.write(samples, 0, samples.length);
                    track.play();
                    Thread.sleep(durationMs + 25);
                    track.stop();
                    track.release();
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    private void loadSavedStats() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        playerScore = prefs.getInt(KEY_PLAYER_SCORE, 0);
        botScore = prefs.getInt(KEY_BOT_SCORE, 0);
        engine.setDifficulty(prefs.getInt(KEY_DIFFICULTY, DominoGameEngine.DIFFICULTY_HARD));
        soundEnabled = prefs.getBoolean(KEY_SOUND_ENABLED, true);
    }

    private void saveStats() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit()
                .putInt(KEY_PLAYER_SCORE, playerScore)
                .putInt(KEY_BOT_SCORE, botScore)
                .putInt(KEY_DIFFICULTY, engine.getDifficulty())
                .putBoolean(KEY_SOUND_ENABLED, soundEnabled)
                .apply();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ROYAL_DARK);
        root.setPadding(dp(6), dp(4), dp(6), dp(4));
        setContentView(root);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(10), dp(4), dp(10), dp(4));
        topBar.setBackground(makePanel(GLASS_BG, GLASS_BORDER, 9));

        tvScoreboard = new TextView(this);
        tvScoreboard.setTextColor(TEXT_BRIGHT);
        tvScoreboard.setTextSize(11);
        tvScoreboard.setTypeface(Typeface.DEFAULT_BOLD);
        tvScoreboard.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f);
        topBar.addView(tvScoreboard, scLp);

        tvStatus = new TextView(this);
        tvStatus.setTextColor(GOLD);
        tvStatus.setTextSize(11);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f);
        topBar.addView(tvStatus, stLp);

        tvVersion = new TextView(this);
        tvVersion.setText("Goal:" + GOAL_SCORE + " | " + APP_VERSION);
        tvVersion.setTextColor(TEXT_SOFT);
        tvVersion.setTextSize(10);
        tvVersion.setTypeface(Typeface.DEFAULT_BOLD);
        tvVersion.setGravity(Gravity.END);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.8f);
        topBar.addView(tvVersion, vLp);

        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        topLp.weight = 0f;
        root.addView(topBar, topLp);

        boardView = new DominoBoardView(this);
        LinearLayout.LayoutParams brdLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        brdLp.topMargin = dp(3);
        brdLp.bottomMargin = dp(3);
        root.addView(boardView, brdLp);

        sideChoiceBar = new LinearLayout(this);
        sideChoiceBar.setOrientation(LinearLayout.HORIZONTAL);
        sideChoiceBar.setVisibility(View.GONE);
        sideChoiceBar.setPadding(0, 0, 0, dp(2));

        Button btnLeft = makeButton("يسار ⬅", BTN_BLUE);
        btnLeft.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingTileIndex >= 0 && pendingTileIndex < engine.getPlayerHand().size()) {
                    playPlayerMove(pendingTileIndex, true);
                }
            }
        });
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, dp(28), 1f);
        lLp.rightMargin = dp(6);
        sideChoiceBar.addView(btnLeft, lLp);

        Button btnRight = makeButton("➡ يمين", BTN_GREEN);
        btnRight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingTileIndex >= 0 && pendingTileIndex < engine.getPlayerHand().size()) {
                    playPlayerMove(pendingTileIndex, false);
                }
            }
        });
        sideChoiceBar.addView(btnRight, new LinearLayout.LayoutParams(0, dp(28), 1f));
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chLp.weight = 0f;
        root.addView(sideChoiceBar, chLp);

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(8), dp(4), dp(8), dp(4));
        bottomBar.setBackground(makePanel(GLASS_BG, GLASS_BORDER, 9));

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scViewLp = new LinearLayout.LayoutParams(
                0, dp(64), 1f);
        scViewLp.rightMargin = dp(8);

        handContainer = new LinearLayout(this);
        handContainer.setOrientation(LinearLayout.HORIZONTAL);
        handContainer.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(handContainer);
        bottomBar.addView(scroll, scViewLp);

        LinearLayout actionsCol = new LinearLayout(this);
        actionsCol.setOrientation(LinearLayout.VERTICAL);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r1Lp.bottomMargin = dp(4);

        btnDrawOrPass = makeButton("اسحب", BTN_AMBER);
        btnDrawOrPass.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onDrawOrPass();
            }
        });
        LinearLayout.LayoutParams drLp = new LinearLayout.LayoutParams(dp(72), dp(29));
        drLp.rightMargin = dp(4);
        row1.addView(btnDrawOrPass, drLp);

        btnDifficulty = makeButton("صعب", BTN_PURPLE);
        btnDifficulty.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cycleDifficulty();
            }
        });
        LinearLayout.LayoutParams dfLp = new LinearLayout.LayoutParams(dp(50), dp(29));
        dfLp.rightMargin = dp(4);
        row1.addView(btnDifficulty, dfLp);

        btnSound = makeButton(soundEnabled ? "صوت" : "صامت", BTN_TEAL);
        btnSound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                soundEnabled = !soundEnabled;
                saveStats();
                btnSound.setText(soundEnabled ? "صوت" : "صامت");
                if (soundEnabled) playDominoSound(2);
            }
        });
        row1.addView(btnSound, new LinearLayout.LayoutParams(dp(46), dp(29)));
        actionsCol.addView(row1, r1Lp);

        Button btnNewRound = makeButton("جولة جديدة", BTN_RED);
        btnNewRound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playDominoSound(2);
                startNewRound();
            }
        });
        actionsCol.addView(btnNewRound, new LinearLayout.LayoutParams(dp(176), dp(29)));

        bottomBar.addView(actionsCol);

        LinearLayout.LayoutParams botLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        botLp.weight = 0f;
        root.addView(bottomBar, botLp);
    }

    private void cycleDifficulty() {
        int next = (engine.getDifficulty() + 1) % 3;
        engine.setDifficulty(next);
        saveStats();
        btnDifficulty.setText(engine.getDifficultyName());
        playDominoSound(2);
        Toast.makeText(this, "مستوى الروبوت: " + engine.getDifficultyName(), Toast.LENGTH_SHORT).show();
    }

    private void startNewRound() {
        handler.removeCallbacksAndMessages(null);
        engine.startNewRound();

        if (playerScore >= GOAL_SCORE || botScore >= GOAL_SCORE) {
            playerScore = 0;
            botScore = 0;
            saveStats();
        }

        roundOver = false;
        pendingTileIndex = -1;
        sideChoiceBar.setVisibility(View.GONE);
        if (boardView != null) {
            boardView.resetCamera();
        }

        playerTurn = engine.doesPlayerStartFirst();
        tvStatus.setText(playerTurn ? "دورك لبدء الجولة" : "الروبوت يبدأ الجولة");

        refreshAll();
        if (!playerTurn) {
            scheduleBotMove();
        }
    }

    private void onHandTileClicked(int index) {
        if (roundOver || !playerTurn || index < 0 || index >= engine.getPlayerHand().size()) return;

        DominoGameEngine.Tile t = engine.getPlayerHand().get(index);
        if (!engine.canPlayTile(t)) {
            playDominoSound(3);
            Toast.makeText(this, "الكرت لا يطابق الأطراف المتاحة", Toast.LENGTH_SHORT).show();
            return;
        }

        if (engine.isChainEmpty()) {
            playPlayerMove(index, true);
            return;
        }

        boolean canLeft = t.matches(engine.getLeftEnd());
        boolean canRight = t.matches(engine.getRightEnd());

        if (canLeft && canRight && engine.getLeftEnd() != engine.getRightEnd()) {
            pendingTileIndex = index;
            sideChoiceBar.setVisibility(View.VISIBLE);
            tvStatus.setText("اختر جهة اللعب: يسار أو يمين");
            playDominoSound(2);
            refreshHandOnly();
        } else if (canLeft) {
            playPlayerMove(index, true);
        } else {
            playPlayerMove(index, false);
        }
    }

    private void playPlayerMove(int index, boolean onLeft) {
        if (!engine.playPlayerTile(index, onLeft)) return;
        playDominoSound(1);

        pendingTileIndex = -1;
        sideChoiceBar.setVisibility(View.GONE);

        if (checkRoundFinished()) return;

        playerTurn = false;
        tvStatus.setText("الروبوت يفكر...");
        refreshAll();
        scheduleBotMove();
    }

    private void onDrawOrPass() {
        if (roundOver || !playerTurn) return;

        if (engine.hasAnyMove(engine.getPlayerHand())) {
            playDominoSound(3);
            Toast.makeText(this, "لديك كرت أخضر صالح للعب", Toast.LENGTH_SHORT).show();
            return;
        }

        if (engine.getBoneyardCount() > 0) {
            DominoGameEngine.Tile drawn = engine.drawForPlayer();
            playDominoSound(2);
            if (drawn != null) {
                tvStatus.setText("سحبت [" + drawn.a + "|" + drawn.b + "]");
            }
            refreshAll();
            checkRoundFinished();
        } else {
            playDominoSound(3);
            tvStatus.setText("تم تمرير الدور للروبوت");
            playerTurn = false;
            pendingTileIndex = -1;
            sideChoiceBar.setVisibility(View.GONE);
            refreshAll();
            if (!checkRoundFinished()) {
                scheduleBotMove();
            }
        }
    }

    private void scheduleBotMove() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                runBotTurn();
            }
        }, 450);
    }

    private void runBotTurn() {
        if (roundOver || playerTurn) return;

        if (engine.drawForBotUntilPlayable()) {
            playDominoSound(2);
            refreshAll();
        }

        DominoGameEngine.BotMove move = engine.chooseBestBotMove();

        if (move != null && engine.executeBotMove(move)) {
            playDominoSound(1);
            if (checkRoundFinished()) return;

            playerTurn = true;
            tvStatus.setText("دورك [" + engine.getLeftEnd() + "] • [" + engine.getRightEnd() + "]");
            refreshAll();
            checkRoundFinished();
        } else {
            if (!checkRoundFinished()) {
                playDominoSound(3);
                playerTurn = true;
                tvStatus.setText("الروبوت مرّر — دورك");
                refreshAll();
            }
        }
    }

    private boolean checkRoundFinished() {
        if (engine.getPlayerHand().isEmpty()) {
            roundOver = true;
            playDominoSound(4);
            int gained = engine.sumHandPips(engine.getBotHand());
            playerScore += gained;
            saveStats();
            tvStatus.setText(playerScore >= GOAL_SCORE
                    ? "بطل المباراة! فزت بـ " + playerScore + " نقطة"
                    : "ضومنة! فزت بالجولة (+" + gained + ")");
            refreshAll();
            return true;
        }

        if (engine.getBotHand().isEmpty()) {
            roundOver = true;
            playDominoSound(3);
            int gained = engine.sumHandPips(engine.getPlayerHand());
            botScore += gained;
            saveStats();
            tvStatus.setText(botScore >= GOAL_SCORE
                    ? "الروبوت حسم المباراة (" + botScore + ")"
                    : "فاز الروبوت بالجولة (+" + gained + ")");
            refreshAll();
            return true;
        }

        if (engine.getBoneyardCount() == 0
                && !engine.hasAnyMove(engine.getPlayerHand())
                && !engine.hasAnyMove(engine.getBotHand())) {
            roundOver = true;
            int pPips = engine.sumHandPips(engine.getPlayerHand());
            int bPips = engine.sumHandPips(engine.getBotHand());

            if (pPips < bPips) {
                int diff = bPips - pPips;
                playerScore += diff;
                saveStats();
                playDominoSound(4);
                tvStatus.setText("قفلت! فزت بأقل نقاط (+" + diff + ")");
            } else if (bPips < pPips) {
                int diff = pPips - bPips;
                botScore += diff;
                saveStats();
                playDominoSound(3);
                tvStatus.setText("قفلت! فاز الروبوت بأقل نقاط (+" + diff + ")");
            } else {
                playDominoSound(2);
                tvStatus.setText("قفلت بتعادل (" + pPips + ")");
            }
            refreshAll();
            return true;
        }

        return false;
    }

    private void refreshAll() {
        tvScoreboard.setText("أنت: " + playerScore + "  |  روبوت: " + botScore
                + "  •  سحب: " + engine.getBoneyardCount());
        btnDifficulty.setText(engine.getDifficultyName());
        btnSound.setText(soundEnabled ? "صوت" : "صامت");

        if (roundOver) {
            btnDrawOrPass.setText("انتهت");
            btnDrawOrPass.setEnabled(false);
        } else if (!playerTurn) {
            btnDrawOrPass.setText("روبوت...");
            btnDrawOrPass.setEnabled(false);
        } else if (engine.hasAnyMove(engine.getPlayerHand())) {
            btnDrawOrPass.setText("جاهز");
            btnDrawOrPass.setEnabled(false);
        } else if (engine.getBoneyardCount() > 0) {
            btnDrawOrPass.setText("اسحب (" + engine.getBoneyardCount() + ")");
            btnDrawOrPass.setEnabled(true);
        } else {
            btnDrawOrPass.setText("تمرير");
            btnDrawOrPass.setEnabled(true);
        }

        refreshHandOnly();

        boardView.updateBoardState(
                engine.getChain(),
                engine.getLeftEnd(),
                engine.getRightEnd(),
                engine.getBotHand().size(),
                engine.getPlayerHand().size(),
                playerTurn,
                roundOver,
                engine.getLastPlacedIndex()
        );
    }

    private void refreshHandOnly() {
        handContainer.removeAllViews();
        for (int i = 0; i < engine.getPlayerHand().size(); i++) {
            final int idx = i;
            DominoGameEngine.Tile t = engine.getPlayerHand().get(i);
            boolean playable = playerTurn && !roundOver && engine.canPlayTile(t);
            boolean isSelected = (idx == pendingTileIndex);

            DominoTileView tileView = new DominoTileView(this, t.a, t.b, playable, isSelected);
            tileView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onHandTileClicked(idx);
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(58));
            if (i > 0) lp.leftMargin = dp(6);
            handContainer.addView(tileView, lp);
        }
    }

    private Button makeButton(String text, int bgColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(TEXT_BRIGHT);
        b.setTextSize(10);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setAllCaps(false);
        b.setTextDirection(View.TEXT_DIRECTION_RTL);
        b.setBackground(makePanel(bgColor, 0xFF93C5FD, 7));
        return b;
    }

    private GradientDrawable makePanel(int fill, int stroke, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(1), stroke);
        return gd;
    }
}
