// Importaciones necesarias para eventos, mensajes y utilidades
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JOptionPane;
import java.util.*;  // Para List, ArrayList, Deque, etc.
import java.util.Locale;

public class CalculadoraController implements ActionListener {

    // Referencia a la vista (interfaz gráfica)
    private DisCalculadora vista;

    // Bandera que indica si después de calcular se inicia una nueva operación
    private boolean nuevaOperacion = false;

    // Constructor: recibe la vista para poder acceder a los botones y campo de texto
    public CalculadoraController(DisCalculadora vista) {
        this.vista = vista;
    }

    // Este método se ejecuta cada vez que se presiona un botón
    @Override
    public void actionPerformed(ActionEvent e) {
        Object source = e.getSource(); // Obtiene el botón que generó el evento

        // ---------------- NÚMEROS ----------------
        if (source == vista.getB0() || source == vista.getB1() || source == vista.getB2() || source == vista.getB3() ||
            source == vista.getB4() || source == vista.getB5() || source == vista.getB6() || source == vista.getB7() ||
            source == vista.getB8() || source == vista.getB9()) {

            // Si se presiona un número después de calcular, limpiar pantalla
            if (nuevaOperacion) {
                vista.getResultado().setText("");
                nuevaOperacion = false;
            }
            // Agrega el número al texto actual
            vista.getResultado().setText(vista.getResultado().getText() + ((javax.swing.JButton) source).getText());
            return;
        }

        // ---------------- OPERADORES + - * / ^ ----------------
        if (source == vista.getMas() || source == vista.getMenos() ||
            source == vista.getMultiplicar() || source == vista.getDivision() ||
            source == vista.getpotenciacion()) {

            String cur = vista.getResultado().getText(); // Texto actual
            String op = ((javax.swing.JButton) source).getText(); // Operador presionado

            // Evita comenzar con operadores inválidos
            if (cur.isEmpty()) {
                if (op.equals("-")) vista.getResultado().setText("-"); // Permitir negativo
            } else {
                // Si ya hay un operador al final, lo reemplaza
                char last = cur.charAt(cur.length() - 1);
                if ("+-*/^".indexOf(last) >= 0) {
                    cur = cur.substring(0, cur.length() - 1) + op;
                    vista.getResultado().setText(cur);
                } else {
                    vista.getResultado().setText(cur + op);
                }
            }
            return;
        }

        // ---------------- BOTÓN IGUAL (=) ----------------
        if (source == vista.getCalcular()) {
            String expr = vista.getResultado().getText(); // Expresión escrita
            if (expr == null || expr.trim().isEmpty()) return;
            try {
                double resultado = evaluateExpression(expr); // Evalúa la expresión
                // Formatea el número y elimina ceros innecesarios
                String out = String.format(Locale.US, "%.8f", resultado).replaceAll("\\.?0+$", "");
                vista.getResultado().setText(out);
                nuevaOperacion = true; // Permite iniciar una nueva operación
            } catch (Exception ex) {
                vista.getResultado().setText("Error");
            }
            return;
        }

        // ---------------- BORRAR TODO (C) ----------------
        if (source == vista.getBorrar()) {
            vista.getResultado().setText("");
            nuevaOperacion = false;
            return;
        }

        // ---------------- VARIABLES ----------------
        if (source == vista.getBx()) {
            vista.getResultado().setText(vista.getResultado().getText() + "x");
            return;
        }

        if (source == vista.gety()) {
            vista.getResultado().setText(vista.getResultado().getText() + "y");
            return;
        }

        // ---------------- FUNCIONES TRIGONOMÉTRICAS ----------------
        if (source == vista.getSin()) {
            vista.getResultado().setText(vista.getResultado().getText() + "sin(");
            return;
        }

        if (source == vista.getCos()) {
            vista.getResultado().setText(vista.getResultado().getText() + "cos(");
            return;
        }

        if (source == vista.getTan()) {
            vista.getResultado().setText(vista.getResultado().getText() + "tan(");
            return;
        }

        if (source == vista.getLn()) {
            vista.getResultado().setText(vista.getResultado().getText() + "ln(");
            return;
        }

        // ---------------- DERIVADA SIMBÓLICA ----------------
        if (source == vista.getDerivada()) {
            String expr = vista.getResultado().getText();
            if (expr == null || expr.trim().isEmpty()) {
                JOptionPane.showMessageDialog(vista, "Ingresa una función primero (ej: x^2+3x-4).");
                return;
            }
            try {
                String deriv = SymbolicMath.derivativeExpression(expr, 'x');
                vista.getResultado().setText(deriv);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(vista, "Error al derivar: " + ex.getMessage());
            }
            return;
        }

        // ---------------- INTEGRAL INDEFINIDA ----------------
        if (source == vista.getIndefinida()) {
            String expr = vista.getResultado().getText();
            if (expr == null || expr.trim().isEmpty()) {
                JOptionPane.showMessageDialog(vista, "Ingresa una función primero (ej: x^2+3x-4).");
                return;
            }
            try {
                String integral = SymbolicMath.integrateExpression(expr, 'x');
                vista.getResultado().setText(integral + " ");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(vista, "Error al integrar: " + ex.getMessage());
            }
            return;
        }

        // ---------------- INTEGRAL DEFINIDA (NUMÉRICA) ----------------
        if (source == vista.getDefinida()) {
            String expr = vista.getResultado().getText();
            if (expr == null || expr.trim().isEmpty()) {
                JOptionPane.showMessageDialog(vista, "Ingresa una función primero (ej: x^2+3x-4).");
                return;
            }

            // Solicita límites
            String sa = JOptionPane.showInputDialog(vista, "Límite inferior (a):");
            if (sa == null) return;
            String sb = JOptionPane.showInputDialog(vista, "Límite superior (b):");
            if (sb == null) return;

            try {
                double a = Double.parseDouble(sa.replace(',', '.'));
                double b = Double.parseDouble(sb.replace(',', '.'));
                // Usa el método Simpson para integrar numéricamente
                double val = SymbolicMath.simpsonIntegral(expr, 'x', a, b, 1000);
                String out = String.format(Locale.US, "%.8f", val).replaceAll("\\.?0+$", "");
                vista.getResultado().setText(out);
            } catch (NumberFormatException nf) {
                JOptionPane.showMessageDialog(vista, "Límites inválidos. Usa punto para decimales (ej: 0.5).");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(vista, "Error al calcular integral definida: " + ex.getMessage());
            }
            return;
        }
    }

    // ===============================================================
    //       MÉTODOS PARA EVALUAR EXPRESIONES ARITMÉTICAS
    // ===============================================================

    // Evalúa una expresión matemática básica (sin variables)
    private static double evaluateExpression(String expr) throws Exception {
        if (expr == null) throw new Exception("Empty");
        expr = expr.replaceAll("\\s+", "").replace(',', '.'); // Limpia espacios y comas

        // Valida que no termine con operador
        if (expr.isEmpty()) throw new Exception("Empty");
        char last = expr.charAt(expr.length() - 1);
        if ("+-*/^".indexOf(last) >= 0) throw new Exception("Expression ends with operator");

        List<String> tokens = tokenize(expr);  // Separa en tokens
        List<String> rpn = toRPN(tokens);      // Convierte a notación polaca inversa (RPN)
        return evalRPN(rpn);                   // Evalúa la RPN
    }

    // Divide la expresión en tokens (números, operadores y paréntesis)
    private static List<String> tokenize(String s) throws Exception {
        List<String> tokens = new ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (Character.isDigit(c) || c == '.') {
                int j = i + 1;
                while (j < s.length() && (Character.isDigit(s.charAt(j)) || s.charAt(j) == '.')) j++;
                tokens.add(s.substring(i, j));
                i = j;
            } else if ("+-*/^()".indexOf(c) >= 0) {
                tokens.add(String.valueOf(c));
                i++;
            } else {
                throw new Exception("Caracter no soportado: " + c);
            }
        }
        return tokens;
    }

    // Convierte lista de tokens a notación polaca inversa (Shunting-yard algorithm)
    private static List<String> toRPN(List<String> tokens) throws Exception {
        List<String> out = new ArrayList<>();
        Deque<String> ops = new ArrayDeque<>();
        String prev = null;

        for (String t : tokens) {
            if (isNumber(t)) {
                out.add(t);
            } else if ("(".equals(t)) {
                ops.push(t);
            } else if (")".equals(t)) {
                while (!ops.isEmpty() && !"(".equals(ops.peek())) out.add(ops.pop());
                if (ops.isEmpty()) throw new Exception("Paréntesis desbalanceados");
                ops.pop(); // Saca el '('
            } else if (isOperator(t)) {
                // Manejo de signo negativo unario
                if (t.equals("-") && (prev == null || (isOperator(prev) || "(".equals(prev)))) {
                    while (!ops.isEmpty() && (precedence("u-") < precedence(ops.peek()) ||
                            (precedence("u-") == precedence(ops.peek()) && isLeftAssoc("u-") && isOperator(ops.peek())))) {
                        out.add(ops.pop());
                    }
                    ops.push("u-");
                } else {
                    while (!ops.isEmpty() && isOperator(ops.peek()) &&
                           ((isLeftAssoc(t) && precedence(t) <= precedence(ops.peek())) ||
                            (!isLeftAssoc(t) && precedence(t) < precedence(ops.peek())))) {
                        out.add(ops.pop());
                    }
                    ops.push(t);
                }
            } else {
                throw new Exception("Token desconocido: " + t);
            }
            prev = t;
        }

        // Mueve los operadores restantes al resultado
        while (!ops.isEmpty()) {
            String o = ops.pop();
            if ("(".equals(o) || ")".equals(o)) throw new Exception("Paréntesis desbalanceados");
            out.add(o);
        }
        return out;
    }

    // Evalúa una lista en notación polaca inversa (RPN)
    private static double evalRPN(List<String> rpn) throws Exception {
        Deque<Double> st = new ArrayDeque<>();
        for (String t : rpn) {
            if (isNumber(t)) st.push(Double.parseDouble(t));
            else if ("u-".equals(t)) {
                if (st.isEmpty()) throw new Exception("Operando faltante para unary -");
                st.push(-st.pop());
            } else if (isOperator(t)) {
                if (st.size() < 2) throw new Exception("Operando faltante");
                double b = st.pop();
                double a = st.pop();
                switch (t) {
                    case "+": st.push(a + b); break;
                    case "-": st.push(a - b); break;
                    case "*": st.push(a * b); break;
                    case "/": st.push(a / b); break;
                    case "^": st.push(Math.pow(a, b)); break;
                    default: throw new Exception("Operador desconocido: " + t);
                }
            } else {
                throw new Exception("Token RPN desconocido: " + t);
            }
        }
        if (st.size() != 1) throw new Exception("Expresión inválida");
        return st.pop();
    }

    // ---------------- Métodos auxiliares ----------------
    private static boolean isNumber(String s) {
        return s.matches("\\d*\\.?\\d+");
    }

    private static boolean isOperator(String s) {
        return Arrays.asList("+", "-", "*", "/", "^", "u-").contains(s);
    }

    private static int precedence(String op) {
        if ("u-".equals(op)) return 4;
        switch (op) {
            case "^": return 3;
            case "*": case "/": return 2;
            case "+": case "-": return 1;
        }
        return 0;
    }

    private static boolean isLeftAssoc(String op) {
        // ^ y u- son asociativos a la derecha
        return !("^".equals(op) || "u-".equals(op));
    }
}
//este código es el controlador principal de una calculadora científica en Java, encargado de manejar todas las acciones que realiza el usuario al presionar los botones de la interfaz. Se encarga de interpretar los números y operadores, evaluar expresiones matemáticas, y realizar operaciones avanzadas como derivadas e integrales.
//Además, contiene un evaluador interno que calcula operaciones básicas (+, −, ×, ÷, ^) con soporte para paréntesis y decimales, y utiliza la clase SymbolicMath para resolver derivadas e integrales simbólicas y definidas. En pocas palabras, es el cerebro lógico que da funcionamiento completo a la calculadora