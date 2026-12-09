package com.minhaj.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class DominoGameEngine {

    public static final int DIFFICULTY_EASY = 0;
    public static final int DIFFICULTY_MEDIUM = 1;
    public static final int DIFFICULTY_HARD = 2;

    public static class Tile {
        public final int a;
        public final int b;

        public Tile(int a, int b) {
            this.a = a;
            this.b = b;
        }

        public boolean isDouble() {
            return a == b;
        }

        public int pips() {
            return a + b;
        }

        public boolean matches(int val) {
            return a == val || b == val;
        }
    }

    public static class PlacedTile {
        public final int left;
        public final int right;

        public PlacedTile(int left, int right) {
            this.left = left;
            this.right = right;
        }

        public boolean isDouble() {
            return left == right;
        }
    }

    public static class BotMove {
        public final int tileIndex;
        public final boolean onLeft;

        public BotMove(int tileIndex, boolean onLeft) {
            this.tileIndex = tileIndex;
            this.onLeft = onLeft;
        }
    }

    private final List<Tile> boneyard = new ArrayList<Tile>();
    private final List<Tile> playerHand = new ArrayList<Tile>();
    private final List<Tile> botHand = new ArrayList<Tile>();
    private final List<PlacedTile> chain = new ArrayList<PlacedTile>();
    private final Random random = new Random();

    private int leftEnd = -1;
    private int rightEnd = -1;
    private int lastPlacedIndex = -1;
    private int difficulty = DIFFICULTY_HARD;

    public void setDifficulty(int difficulty) {
        this.difficulty = difficulty;
    }

    public int getDifficulty() {
        return difficulty;
    }

    public String getDifficultyName() {
        switch (difficulty) {
            case DIFFICULTY_EASY:
                return "سهل";
            case DIFFICULTY_MEDIUM:
                return "متوسط";
            default:
                return "صعب";
        }
    }

    public void startNewRound() {
        boneyard.clear();
        playerHand.clear();
        botHand.clear();
        chain.clear();
        leftEnd = -1;
        rightEnd = -1;
        lastPlacedIndex = -1;

        for (int i = 0; i <= 6; i++) {
            for (int j = i; j <= 6; j++) {
                boneyard.add(new Tile(i, j));
            }
        }
        Collections.shuffle(boneyard, random);

        for (int i = 0; i < 7; i++) {
            playerHand.add(boneyard.remove(0));
            botHand.add(boneyard.remove(0));
        }
    }

    public boolean doesPlayerStartFirst() {
        int pDouble = highestDouble(playerHand);
        int bDouble = highestDouble(botHand);
        if (pDouble != bDouble) {
            return pDouble > bDouble;
        }
        return highestSum(playerHand) >= highestSum(botHand);
    }

    private int highestDouble(List<Tile> hand) {
        int best = -1;
        for (Tile t : hand) {
            if (t.isDouble() && t.a > best) best = t.a;
        }
        return best;
    }

    private int highestSum(List<Tile> hand) {
        int best = -1;
        for (Tile t : hand) {
            if (t.pips() > best) best = t.pips();
        }
        return best;
    }

    public List<Tile> getPlayerHand() {
        return playerHand;
    }

    public List<Tile> getBotHand() {
        return botHand;
    }

    public List<PlacedTile> getChain() {
        return chain;
    }

    public int getBoneyardCount() {
        return boneyard.size();
    }

    public int getLeftEnd() {
        return leftEnd;
    }

    public int getRightEnd() {
        return rightEnd;
    }

    public int getLastPlacedIndex() {
        return lastPlacedIndex;
    }

    public boolean isChainEmpty() {
        return chain.isEmpty();
    }

    public boolean canPlayTile(Tile t) {
        if (t == null) return false;
        if (chain.isEmpty()) return true;
        return t.matches(leftEnd) || t.matches(rightEnd);
    }

    public boolean hasAnyMove(List<Tile> hand) {
        for (Tile t : hand) {
            if (canPlayTile(t)) return true;
        }
        return false;
    }

    public Tile drawForPlayer() {
        if (boneyard.isEmpty()) return null;
        Tile t = boneyard.remove(0);
        playerHand.add(t);
        return t;
    }

    public boolean drawForBotUntilPlayable() {
        boolean drewAny = false;
        while (!hasAnyMove(botHand) && !boneyard.isEmpty()) {
            botHand.add(boneyard.remove(0));
            drewAny = true;
        }
        return drewAny;
    }

    public boolean playPlayerTile(int index, boolean onLeft) {
        if (index < 0 || index >= playerHand.size()) return false;
        Tile t = playerHand.get(index);
        if (!placeTile(t, onLeft)) return false;
        playerHand.remove(index);
        return true;
    }

    public BotMove chooseBestBotMove() {
        List<BotMove> validMoves = new ArrayList<BotMove>();
        for (int i = 0; i < botHand.size(); i++) {
            Tile t = botHand.get(i);
            if (chain.isEmpty()) {
                validMoves.add(new BotMove(i, true));
            } else {
                if (t.matches(leftEnd)) validMoves.add(new BotMove(i, true));
                if (t.matches(rightEnd)) validMoves.add(new BotMove(i, false));
            }
        }

        if (validMoves.isEmpty()) return null;

        if (difficulty == DIFFICULTY_EASY) {
            return validMoves.get(random.nextInt(validMoves.size()));
        }

        BotMove best = validMoves.get(0);
        int bestScore = Integer.MIN_VALUE;

        for (BotMove move : validMoves) {
            Tile t = botHand.get(move.tileIndex);
            int score = scoreMove(t, move.tileIndex, move.onLeft);
            if (difficulty == DIFFICULTY_MEDIUM) {
                score += random.nextInt(14);
            }
            if (score > bestScore) {
                bestScore = score;
                best = move;
            }
        }
        return best;
    }

    public boolean executeBotMove(BotMove move) {
        if (move == null || move.tileIndex < 0 || move.tileIndex >= botHand.size()) return false;
        Tile t = botHand.get(move.tileIndex);
        if (!placeTile(t, move.onLeft)) return false;
        botHand.remove(move.tileIndex);
        return true;
    }

    private int scoreMove(Tile t, int skipIdx, boolean onLeft) {
        int score = t.pips() * 3 + (t.isDouble() ? 10 : 0);

        if (botHand.size() - 1 == 0) {
            score += 150;
        } else if (botHand.size() - 1 == 1) {
            score += 30;
        }

        if (chain.isEmpty()) {
            score += countMatching(botHand, skipIdx, t.a) * 7;
            score += countMatching(botHand, skipIdx, t.b) * 7;
            return score;
        }

        int nextLeft = leftEnd;
        int nextRight = rightEnd;

        if (onLeft) {
            nextLeft = (t.a == leftEnd) ? t.b : t.a;
        } else {
            nextRight = (t.a == rightEnd) ? t.b : t.a;
        }

        int leftSupport = countMatching(botHand, skipIdx, nextLeft);
        int rightSupport = countMatching(botHand, skipIdx, nextRight);

        score += (leftSupport + rightSupport) * 9;

        if (leftSupport == 0 && nextLeft >= 5) score -= 12;
        if (rightSupport == 0 && nextRight >= 5) score -= 12;

        int seenLeft = countSeenOnBoard(nextLeft);
        int seenRight = countSeenOnBoard(nextRight);
        if (seenLeft >= 6) score += 10;
        if (seenRight >= 6) score += 10;

        return score;
    }

    private int countMatching(List<Tile> hand, int skipIdx, int val) {
        int count = 0;
        for (int i = 0; i < hand.size(); i++) {
            if (i == skipIdx) continue;
            if (hand.get(i).matches(val)) count++;
        }
        return count;
    }

    private int countSeenOnBoard(int val) {
        int count = 0;
        for (PlacedTile pt : chain) {
            if (pt.left == val) count++;
            if (pt.right == val) count++;
        }
        for (Tile t : botHand) {
            if (t.matches(val)) count++;
        }
        return count;
    }

    private boolean placeTile(Tile t, boolean onLeft) {
        if (chain.isEmpty()) {
            chain.add(new PlacedTile(t.a, t.b));
            leftEnd = t.a;
            rightEnd = t.b;
            lastPlacedIndex = 0;
            return true;
        }

        if (onLeft) {
            if (t.b == leftEnd) {
                chain.add(0, new PlacedTile(t.a, t.b));
                leftEnd = t.a;
                lastPlacedIndex = 0;
                return true;
            } else if (t.a == leftEnd) {
                chain.add(0, new PlacedTile(t.b, t.a));
                leftEnd = t.b;
                lastPlacedIndex = 0;
                return true;
            }
        } else {
            if (t.a == rightEnd) {
                chain.add(new PlacedTile(t.a, t.b));
                rightEnd = t.b;
                lastPlacedIndex = chain.size() - 1;
                return true;
            } else if (t.b == rightEnd) {
                chain.add(new PlacedTile(t.b, t.a));
                rightEnd = t.a;
                lastPlacedIndex = chain.size() - 1;
                return true;
            }
        }
        return false;
    }

    public int sumHandPips(List<Tile> hand) {
        int sum = 0;
        for (Tile t : hand) {
            sum += t.pips();
        }
        return sum;
    }
}
