import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import javax.swing.*;

public class ScientificCalculator extends JFrame implements ActionListener {
    private JTextField display;
    private Connection conn;

    public ScientificCalculator() {
        setTitle("Scientific Calculator with MySQL Log");
        setSize(400, 600);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        display = new JTextField();
        display.setFont(new Font("Arial", Font.BOLD, 22));
        display.setEditable(false);
        display.setHorizontalAlignment(SwingConstants.RIGHT);
        add(display, BorderLayout.NORTH);

        JPanel buttonPanel = new JPanel(new GridLayout(8, 4, 5, 5));
        String[] buttons = {
            "7","8","9","/",
            "4","5","6","*",
            "1","2","3","-",
            "0",".","=","+",
            "sqrt","cbrt","log","^",
            "sin","cos","tan","Clear",
            "asin","acos","atan","History"
        };

        for (String b : buttons) {
            JButton btn = new JButton(b);
            btn.setFont(new Font("Arial", Font.BOLD, 16));
            btn.setBackground(Color.LIGHT_GRAY);
            btn.addActionListener(this);
            buttonPanel.add(btn);
        }

        add(buttonPanel, BorderLayout.CENTER);
        connectDB();
        setVisible(true);
    }

    private void connectDB() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            conn = DriverManager.getConnection(
                "jdbc:mysql://localhost:3306/SCalculatorDB", // Database changed
                "root", "RA2411003011277@"
            );
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "DB connection failed: " + e.getMessage());
        }
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        String cmd = e.getActionCommand();

        if (cmd.equals("Clear")) {
            display.setText("");
        } else if (cmd.equals("=")) {
            try {
                double result = evaluateExpression(display.getText());
                display.setText(String.valueOf(result));
                saveToDatabase(display.getText(), String.valueOf(result));
            } catch (Exception ex) {
                display.setText("Error");
            }
        } else if (cmd.equals("History")) {
            showHistory();
        } else {
            display.setText(display.getText() + cmd);
        }
    }

    private void saveToDatabase(String expression, String result) {
        try {
            PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO calculations (expression, result) VALUES (?, ?)"
            );
            ps.setString(1, expression);
            ps.setString(2, result);
            ps.executeUpdate();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Database insert failed: " + e.getMessage());
        }
    }

    private void showHistory() {
        try {
            Statement st = conn.createStatement();
            ResultSet rs = st.executeQuery("SELECT * FROM calculations ORDER BY id DESC LIMIT 10");
            StringBuilder sb = new StringBuilder("Last 10 Calculations:\n\n");
            while (rs.next()) {
                sb.append(rs.getString("expression"))
                  .append(" = ")
                  .append(rs.getString("result"))
                  .append("\n");
            }
            JOptionPane.showMessageDialog(this, sb.toString());
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Unable to load history: " + e.getMessage());
        }
    }

    private double evaluateExpression(String expression) {
        return new ExpressionParser().parse(expression);
    }

    // --- INTERNAL CLASS FOR EXPRESSION PARSING ---
    private static class ExpressionParser {
        private int pos = -1, ch;

        private void nextChar(String str) {
            ch = (++pos < str.length()) ? str.charAt(pos) : -1;
        }

        private boolean eat(int charToEat, String str) {
            while (ch == ' ') nextChar(str);
            if (ch == charToEat) {
                nextChar(str);
                return true;
            }
            return false;
        }

        public double parse(String str) {
            nextChar(str);
            double x = parseExpression(str);
            if (pos < str.length()) throw new RuntimeException("Unexpected: " + (char) ch);
            return x;
        }

        private double parseExpression(String str) {
            double x = parseTerm(str);
            while (true) {
                if (eat('+', str)) x += parseTerm(str);
                else if (eat('-', str)) x -= parseTerm(str);
                else return x;
            }
        }

        private double parseTerm(String str) {
            double x = parseFactor(str);
            while (true) {
                if (eat('*', str)) x *= parseFactor(str);
                else if (eat('/', str)) x /= parseFactor(str);
                else if (eat('^', str)) x = Math.pow(x, parseFactor(str));
                else return x;
            }
        }

        private double parseFactor(String str) {
            if (eat('+', str)) return parseFactor(str);
            if (eat('-', str)) return -parseFactor(str);

            double x;
            int startPos = this.pos;

            if (eat('(', str)) { 
                x = parseExpression(str); 
                eat(')', str);
            } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                while ((ch >= '0' && ch <= '9') || ch == '.') nextChar(str);
                x = Double.parseDouble(str.substring(startPos, this.pos));
            } else if (ch >= 'a' && ch <= 'z') {
                while (ch >= 'a' && ch <= 'z') nextChar(str);
                String func = str.substring(startPos, this.pos);
                x = parseFactor(str);
                switch (func) {
                    case "sqrt": x = Math.sqrt(x); break;
                    case "cbrt": x = Math.cbrt(x); break;
                    case "log": x = Math.log10(x); break;
                    case "sin": x = Math.sin(Math.toRadians(x)); break;
                    case "cos": x = Math.cos(Math.toRadians(x)); break;
                    case "tan": x = Math.tan(Math.toRadians(x)); break;
                    case "asin": x = Math.toDegrees(Math.asin(x)); break;
                    case "acos": x = Math.toDegrees(Math.acos(x)); break;
                    case "atan": x = Math.toDegrees(Math.atan(x)); break;
                    default: throw new RuntimeException("Unknown function: " + func);
                }
            } else {
                throw new RuntimeException("Unexpected: " + (char) ch);
            }
            return x;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ScientificCalculator());
    }
}
