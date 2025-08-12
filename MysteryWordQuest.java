import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import javax.swing.Timer;

// Custom exception class
class InvalidGuessException extends Exception {
    public InvalidGuessException(String message) {
        super(message);
    }
}

// Parent class
abstract class GameEntity {
    protected String name;
    public GameEntity(String name) { this.name = name; }
    public abstract void interact();
}

// Child classes
class Player extends GameEntity {
    private int score;
    private int lives;

    // Overloaded constructors
    public Player(String name) { this(name, 5); }
    public Player(String name, int lives) {
        super(name);
        this.lives = lives;
        this.score = 0;
    }

    public int getScore() { return score; }
    public void addScore(int pts) { score += pts; }
    public int getLives() { return lives; }
    public void loseLife() { lives--; }

    @Override
    public void interact() {
        System.out.println(name + " is ready to play.");
    }
}

class Enemy extends GameEntity {
    public Enemy(String name) { super(name); }
    @Override
    public void interact() {
        System.out.println(name + " attacks!");
    }
}

// Interface with 2+ classes implementing it
interface Guessable {
    void guessLetter(char letter) throws InvalidGuessException;
}

class WordPuzzle implements Guessable {
    private String word;
    private char[] currentGuess;

    public WordPuzzle(String word) {
        this.word = word.toUpperCase();
        currentGuess = new char[word.length()];
        Arrays.fill(currentGuess, '_');
    }

    @Override
    public void guessLetter(char letter) throws InvalidGuessException {
        if (!Character.isLetter(letter)) {
            throw new InvalidGuessException("Guess must be a letter!");
        }
        letter = Character.toUpperCase(letter);
        boolean found = false;
        for (int i = 0; i < word.length(); i++) {
            if (word.charAt(i) == letter) {
                currentGuess[i] = letter;
                found = true;
            }
        }
        if (!found) throw new InvalidGuessException("Letter not in the word.");
    }

    public String getCurrentGuess() { return new String(currentGuess); }
    public boolean isComplete() { return word.equals(getCurrentGuess()); }
}

// High score manager with file I/O
class HighScoreManager {
    private static final String FILE_NAME = "highscores.txt";
    private Map<String, Integer> scores = new HashMap<>();

    public HighScoreManager() { loadScores(); }

    private void loadScores() {
        try (BufferedReader br = new BufferedReader(new FileReader(FILE_NAME))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",");
                if(parts.length == 2)
                    scores.put(parts[0], Integer.parseInt(parts[1]));
            }
        } catch (IOException ignored) {}
    }

    public void saveScores() {
        try (BufferedWriter bw = new BufferedWriter(new FileWriter(FILE_NAME))) {
            for (var e : scores.entrySet())
                bw.write(e.getKey() + "," + e.getValue() + "\n");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void addScore(String player, int score) {
        scores.put(player, Math.max(scores.getOrDefault(player, 0), score));
    }

    public String getTopScores() {
        StringBuilder sb = new StringBuilder();
        scores.entrySet().stream()
                .sorted((a,b) -> b.getValue() - a.getValue())
                .limit(5)
                .forEach(e -> sb.append(e.getKey()).append(": ").append(e.getValue()).append("\n"));
        return sb.toString();
    }
}

// Main game GUI class
public class MysteryWordQuest extends JFrame implements Guessable {

    private JLabel wordLabel, livesLabel, scoreLabel, messageLabel;
    private JTextField guessInput;
    private JButton guessButton;
    private Player player;
    private WordPuzzle puzzle;
    private Set<Character> guessedLetters = new HashSet<>();
    private HighScoreManager highScores;
    private Queue<Character> lastGuesses = new LinkedList<>();

    private Timer animationTimer;
    private Color originalMessageColor;

    private BufferedImage dragonImage;

    // Overloaded constructors
    public MysteryWordQuest(String playerName) {
        this(playerName, 5);
    }

    public MysteryWordQuest(String playerName, int lives) {
        super("Mystery Word Quest");
        player = new Player(playerName, lives);
        puzzle = new WordPuzzle(chooseRandomWord());
        highScores = new HighScoreManager();

        loadDragonImage();

        setupGUI();
        updateLabels();

        originalMessageColor = Color.BLACK;
        animationTimer = new Timer(300, e -> {
            if (messageLabel.getForeground() == Color.RED) {
                messageLabel.setForeground(originalMessageColor);
            } else {
                messageLabel.setForeground(Color.RED);
            }
        });
    }

    private void loadDragonImage() {
        try {
            dragonImage = ImageIO.read(getClass().getResource("/dragon.png"));
        } catch (Exception e) {
            System.out.println("Dragon image not found, skipping image load.");
            dragonImage = null;
        }
    }

    private void setupGUI() {
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(700, 400);
        setLayout(new BorderLayout());

        wordLabel = new JLabel();
        wordLabel.setFont(new Font("Monospaced", Font.BOLD, 48));
        wordLabel.setHorizontalAlignment(SwingConstants.CENTER);
        add(wordLabel, BorderLayout.NORTH);

        JPanel centerPanel = new JPanel() {
            // Paint the dragon image behind center panel components
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (dragonImage != null) {
                    int x = (getWidth() - dragonImage.getWidth()) / 2;
                    int y = (getHeight() - dragonImage.getHeight()) / 2;
                    g.drawImage(dragonImage, x, y, this);
                }
            }
        };
        centerPanel.setOpaque(false);
        guessInput = new JTextField(5);
        guessInput.setToolTipText("Enter a letter to guess");
        guessButton = new JButton("Guess");
        guessButton.setToolTipText("Click to submit your guess");

        centerPanel.add(new JLabel("Your Guess: "));
        centerPanel.add(guessInput);
        centerPanel.add(guessButton);
        add(centerPanel, BorderLayout.CENTER);

        JPanel statusPanel = new JPanel(new GridLayout(3, 1));
        livesLabel = new JLabel();
        scoreLabel = new JLabel();
        messageLabel = new JLabel("Welcome to Mystery Word Quest!");
        statusPanel.add(livesLabel);
        statusPanel.add(scoreLabel);
        statusPanel.add(messageLabel);
        add(statusPanel, BorderLayout.SOUTH);

        guessButton.addActionListener(e -> {
            String input = guessInput.getText().trim();
            if (input.length() != 1) {
                JOptionPane.showMessageDialog(this, "Enter exactly one letter.", "Invalid Input", JOptionPane.ERROR_MESSAGE);
                return;
            }
            try {
                guessLetter(input.charAt(0));
            } catch (InvalidGuessException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid Guess", JOptionPane.WARNING_MESSAGE);
                messageLabel.setText(ex.getMessage());
                animationTimer.start();
                new Timer(1000, ev -> animationTimer.stop()).start();
                return;
            }
            guessInput.setText("");
            updateLabels();
            checkGameOver();
        });

        setLocationRelativeTo(null);
        setVisible(true);
    }

    private String chooseRandomWord() {
        String[] words = {"DRAGON", "QUEST", "MYSTERY", "JAVA", "SWORD", "CASTLE"};
        Random rand = new Random();
        return words[rand.nextInt(words.length)];
    }

    private void updateLabels() {
        wordLabel.setText(formatWord(puzzle.getCurrentGuess()));
        livesLabel.setText("Lives: " + player.getLives());
        scoreLabel.setText("Score: " + player.getScore());
        messageLabel.setForeground(originalMessageColor);
    }

    private String formatWord(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            sb.append(c).append(' ');
        }
        return sb.toString();
    }

    private void checkGameOver() {
        if (puzzle.isComplete()) {
            messageLabel.setText("You WIN! The word was " + puzzle.getCurrentGuess());
            player.addScore(10);
            highScores.addScore(player.name, player.getScore());
            highScores.saveScores();
            showHighScores();
            guessButton.setEnabled(false);
            guessInput.setEnabled(false);
        } else if (player.getLives() <= 0) {
            messageLabel.setText("Game Over! The word was " + puzzle.word);
            guessButton.setEnabled(false);
            guessInput.setEnabled(false);
            showHighScores();
        }
    }

    private void showHighScores() {
        JOptionPane.showMessageDialog(this, "High Scores:\n" + highScores.getTopScores());
    }

    @Override
    public void guessLetter(char letter) throws InvalidGuessException {
        letter = Character.toUpperCase(letter);
        if (!Character.isLetter(letter)) {
            throw new InvalidGuessException("Invalid character guessed!");
        }
        if (guessedLetters.contains(letter)) {
            throw new InvalidGuessException("Letter '" + letter + "' already guessed!");
        }
        guessedLetters.add(letter);
        lastGuesses.add(letter);
        if (lastGuesses.size() > 5) lastGuesses.poll(); // keep last 5 guesses

        try {
            puzzle.guessLetter(letter);
            player.addScore(2);
        } catch (InvalidGuessException ex) {
            player.loseLife();
            throw ex;  // re-throw to be caught in ActionListener
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new MysteryWordQuest("Hero"));
    }
}
