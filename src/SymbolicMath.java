import java.util.*;
import java.util.regex.*;
import java.util.Locale;

/**
 * SymbolicMath
 *
 * Biblioteca ligera para:
 *  - Derivar simbólicamente expresiones sencillas (polinomios, funciones elementales).
 *  - Integrar simbólicamente expresiones sencillas (polinomios, funciones elementales).
 *  - Evaluar numéricamente expresiones (útil para integrales definidas por Simpson).
 *
 * Notas:
 *  - El parser es sencillo y orientado a expresiones como: 2*x^3 + 3*x - 5, sin espacios obligatorios.
 *  - Soporta funciones: sin, cos, tan, ln, exp, sqrt, y constantes como e y pi en la evaluación numérica.
 *  - Muchas decisiones de diseño están hechas para mantener el código simple, no para cubrir CAS completos.
 */
public class SymbolicMath {

    // Formatea doubles a texto con máximo 8 decimales y quita ceros sobrantes
    private static String fmtDouble(double d) {
        String s = String.format(Locale.US, "%.8f", d).replaceAll("\\.?0+$", "");
        if ("-0".equals(s)) s = "0"; // evita "-0"
        return s;
    }

    // -------------------- PUBLIC API --------------------

    /**
     * derivativeExpression
     * - Entrada: expr (ej: "x^2+3x"), varHint (ej 'x')
     * - Salida: texto con la derivada simplificada (o "0" si falla)
     * - Flujo: detecta variable -> calcula derivada top-level -> simplifica -> normaliza funciones
     *
     * Sección: DERIVADAS (Eli Emmanuel)
     */
    public static String derivativeExpression(String expr, char varHint) {
        if (expr == null) return "0";
        expr = expr.replaceAll("\\s+", ""); // quitar espacios
        if (expr.isEmpty()) return "0";
        try {
            char var = detectVariable(expr, varHint);      // detectar variable (x, y, ...)
            String d = derivativeTop(expr, var);           // calcular derivada top-level
            d = simplify(d);                               // simplificar texto resultante
            d = normalizeFunctions(d, var);                // normalizar sinx -> sin(x) etc.
            return d.isEmpty() ? "0" : d;
        } catch (Exception ex) {
            return "0";
        }
    }

    /**
     * integrateExpression
     * - Entrada: expr, varHint
     * - Salida: primitiva simbólica + " + C" o mensaje de fallo
     * - Flujo: detecta var -> intenta integrar top-level -> simplifica y normaliza -> añade " + C"
     *
     * Sección: INTEGRALES (Karla)
     */
    public static String integrateExpression(String expr, char varHint) {
        if (expr == null) return "No puedo resolver esta integral simbólicamente";
        expr = expr.replaceAll("\\s+", "");
        if (expr.isEmpty()) return "No puedo resolver esta integral simbólicamente";
        try {
            char var = detectVariable(expr, varHint);
            String res = integrateTop(expr, var); // devuelve null si no soportado
            if (res == null || res.isEmpty()) return "No puedo resolver esta integral simbólicamente";

            // simplificar resultado
            res = simplify(res);
            if (res.isEmpty()) return "No puedo resolver esta integral simbólicamente";

            // normalizar funciones (ej: cosx -> cos(x))
            res = normalizeFunctions(res, var);

            // limpieza agresiva de "C" repetidas (evita "+ C + C" etc.)
            res = res.replaceAll("(\\s*\\+\\s*C\\s*)+", "");
            res = res.trim();
            if (res.isEmpty()) return "No puedo resolver esta integral simbólicamente";

            // añadir una sola vez " + C"
            return res + " + C";
        } catch (Exception ex) {
            return "No puedo resolver esta integral simbólicamente";
        }
    }

    /**
     * simpsonIntegral
     * - Integral definida numérica mediante regla de Simpson.
     * - Antes de integrar numéricamente verifica si la integral simbólica es "simple" (integrateTop != null).
     * - Si integrateTop devuelve null, lanza Exception para indicar que no puede resolver simbólicamente.
     *
     * Sección: INTEGRALES (Karla)
     */
    public static double simpsonIntegral(String expr, char varHint, double a, double b, int n) throws Exception {
        if (n % 2 != 0) n++; // n debe ser par
        char var = detectVariable(expr, varHint);
        // comprobar si la integral simbólica es simple
        if (integrateTop(expr, var) == null) throw new Exception("No puedo resolver esta integral simbólicamente");

        double h = (b - a) / n;
        double sum = eval(expr, var, a) + eval(expr, var, b);
        for (int i = 1; i < n; i++) {
            double x = a + i * h;
            sum += eval(expr, var, x) * (i % 2 == 0 ? 2 : 4);
        }
        return sum * h / 3.0;
    }

    // -------------------- VARIABLE DETECCIÓN --------------------
    /**
     * Detecta la variable en la expresión:
     * - Si aparece varHint lo usa.
     * - Si no, busca una letra sola (no e, no funciones reservadas).
     */
    private static char detectVariable(String expr, char varHint) {
        if (expr == null || expr.isEmpty()) return varHint;
        if (expr.indexOf(varHint) >= 0) return varHint;

        Set<String> reserved = new HashSet<>(Arrays.asList("sin","cos","tan","ln","exp","sqrt","pi"));
        int i = 0;
        while (i < expr.length()) {
            char c = expr.charAt(i);
            if (Character.isLetter(c)) {
                int j = i+1;
                while (j < expr.length() && Character.isLetter(expr.charAt(j))) j++;
                String token = expr.substring(i, j).toLowerCase();
                if (token.length() == 1 && !token.equals("e") && !reserved.contains(token)) {
                    return token.charAt(0);
                }
                i = j;
            } else i++;
        }
        return varHint;
    }

    // -------------------- DERIVADAS --------------------
    // Sección: DERIVADAS (Eli Emmanuel)

    /**
     * derivativeTop
     * - Divide la expresión en términos top-level (splitTop), deriva cada término y une resultados.
     * - Normaliza signos como ++, +-, --, etc., y devuelve "0" si queda vacío.
     */
    private static String derivativeTop(String expr, char var) {
        List<String> terms = splitTop(expr); // ej: +2*x^2, -3*x
        StringBuilder out = new StringBuilder();
        for (String t : terms) {
            String d = deriveTerm(t, var);     // deriva cada término
            if (d != null && !d.isEmpty()) out.append(d);
        }
        String s = out.toString()
                .replaceAll("\\+\\+", "+").replaceAll("\\+\\-", "-")
                .replaceAll("\\-\\+", "-").replaceAll("\\-\\-", "+");
        if (s.startsWith("+")) s = s.substring(1);
        return s.isEmpty() ? "0" : s;
    }

    /**
     * deriveTerm
     * - Deriva un "término con signo" en formato (+|-)body.
     * - Maneja constantes, potencias var^n, coeficientes c*var^n, funciones elementales sin, cos, tan, ln, exp.
     * - Manejo simple del producto top-level (f*g) aplicando regla del producto recursivamente.
     * - Si el término no es derivable por las reglas implementadas devuelve "" (término que desaparece, p.ej constantes).
     *
     * Sección: DERIVADAS (Eli Emmanuel)
     */
    private static String deriveTerm(String signed, char var) {
        if (signed == null || signed.length() < 2) return "";
        char sign = signed.charAt(0);
        String t = signed.substring(1);
        String varS = String.valueOf(var);

        // constante -> derivada 0 (no se devuelve nada)
        if (t.matches("[0-9]*\\.?[0-9]+")) return "";

        // var^n
        Matcher m = Pattern.compile(Pattern.quote(varS) + "\\^(\\d+)").matcher(t);
        if (m.matches()) {
            int n = Integer.parseInt(m.group(1));
            int p = n - 1;
            if (p == 0) return signPrefix(sign) + fmtDouble(n);
            return signPrefix(sign) + fmtDouble(n) + "*" + varS + (p == 1 ? "" : ("^" + p));
        }

        // c*var^n or c*var
        m = Pattern.compile("([0-9]*\\.?[0-9]+)\\*?" + Pattern.quote(varS) + "(?:\\^(\\d+))?").matcher(t);
        if (m.matches()) {
            double c = Double.parseDouble(m.group(1));
            String powS = m.group(2);
            int n = (powS == null) ? 1 : Integer.parseInt(powS);
            double newCoef = c * n;
            int newPow = n - 1;
            if (newPow == 0) return signPrefix(sign) + fmtDouble(newCoef);
            return signPrefix(sign) + fmtDouble(newCoef) + "*" + varS + (newPow == 1 ? "" : ("^" + newPow));
        }

        // caso var sin coeficiente
        if (t.equals(varS)) return signPrefix(sign) + "1";

        // funciones elementales derivadas directas
        if (t.equals("sin(" + varS + ")")) return signPrefix(sign) + "cos(" + varS + ")";
        if (t.equals("cos(" + varS + ")")) return signPrefix(sign) + "-sin(" + varS + ")";
        if (t.equals("tan(" + varS + ")")) return signPrefix(sign) + "1/cos(" + varS + ")^2";
        if (t.equals("ln(" + varS + ")")) return signPrefix(sign) + "1/" + varS;
        if (t.equals("exp(" + varS + ")") || t.equals("e^" + varS) || t.equals("e^(" + varS + ")"))
            return signPrefix(sign) + "exp(" + varS + ")";

        // producto top-level: aplica regla del producto
        int mul = topOp(t, '*');
        if (mul > 0) {
            String f = t.substring(0, mul), g = t.substring(mul + 1);
            String df = derivativeTop((f.startsWith("+")||f.startsWith("-"))?f:"+"+f, var);
            String dg = derivativeTop((g.startsWith("+")||g.startsWith("-"))?g:"+"+g, var);
            String left = "(" + (df.isEmpty() ? "0" : df) + ")*(" + g + ")";
            String right = "(" + f + ")*(" + (dg.isEmpty() ? "0" : dg) + ")";
            return signPrefix(sign) + "(" + left + "+" + right + ")";
        }

        // paréntesis: deriva interior si es posible
        if (t.startsWith("(") && t.endsWith(")")) {
            String inner = t.substring(1, t.length()-1);
            String d = derivativeTop(inner, var);
            if (!d.isEmpty()) return signPrefix(sign) + "(" + d + ")";
        }

        // si no coincide con ningún patrón conocido, devuelve vacío (no soportado en este caso)
        return "";
    }

    // -------------------- INTEGRACIÓN SIMBÓLICA --------------------
    // Sección: INTEGRALES (Karla)

    /**
     * integrateTop
     * - Divide la expresión top-level en términos y llama a integrateTerm para cada uno.
     * - Si algún término no está soportado devuelve null (indicando integral no simple).
     */
    private static String integrateTop(String expr, char var) {
        List<String> terms = splitTop(expr);
        StringBuilder out = new StringBuilder();
        for (String t : terms) {
            String it = integrateTerm(t, var);
            if (it == null) return null; // no soportado
            if (!it.isEmpty()) out.append(it);
        }
        String res = out.toString();
        if (res.startsWith("+")) res = res.substring(1);
        return res;
    }

    /**
     * integrateTerm
     * - Integra un término con signo en formato (+|-)body.
     * - Soporta constantes, potencias, c*var^n, 1/var -> ln|x|, y algunas funciones elementales.
     * - Maneja producto de polinomio * función simple (por partes / reglas conocidas) mediante integratePolyFunc.
     * - Devuelve null si no puede integrar ese término simbólicamente.
     *
     * Sección: INTEGRALES (Karla)
     */
    private static String integrateTerm(String signed, char var) {
        if (signed == null || signed.length() < 2) return "";
        char sign = signed.charAt(0);
        String t = signed.substring(1);
        String varS = String.valueOf(var);

        // constante -> c * x
        if (t.matches("[0-9]*\\.?[0-9]+")) {
            return signPrefix(sign) + t + "*" + varS;
        }

        // 1/var -> ln|var|
        if (t.equals("1/" + varS) || t.equals(varS + "^-1")) {
            return signPrefix(sign) + "ln|" + varS + "|";
        }

        // var^n -> var^(n+1)/(n+1)
        Matcher m = Pattern.compile(Pattern.quote(varS) + "\\^(\\d+)").matcher(t);
        if (m.matches()) {
            int n = Integer.parseInt(m.group(1));
            double coef = 1.0 / (n + 1.0);
            String pow = varS + "^" + (n + 1);
            return signPrefix(sign) + fmtDouble(coef) + "*" + pow;
        }

        // c * var^n
        m = Pattern.compile("([0-9]*\\.?[0-9]+)\\*?" + Pattern.quote(varS) + "\\^(\\d+)").matcher(t);
        if (m.matches()) {
            double c = Double.parseDouble(m.group(1));
            int n = Integer.parseInt(m.group(2));
            double coef = c / (n + 1.0);
            String pow = varS + "^" + (n + 1);
            return signPrefix(sign) + fmtDouble(coef) + "*" + pow;
        }

        // c * var  (o var)
        m = Pattern.compile("([0-9]*\\.?[0-9]+)\\*?" + Pattern.quote(varS)).matcher(t);
        if (m.matches()) {
            double c = Double.parseDouble(m.group(1));
            double coef = c / 2.0;
            return signPrefix(sign) + fmtDouble(coef) + "*" + varS + "^2";
        }
        if (t.equals(varS)) return signPrefix(sign) + "1/2*" + varS + "^2";

        // integrales de funciones elementales
        if (t.equals("sin(" + varS + ")")) return signPrefix(sign) + "-cos(" + varS + ")";
        if (t.equals("cos(" + varS + ")")) return signPrefix(sign) + "sin(" + varS + ")";
        if (t.equals("tan(" + varS + ")")) return signPrefix(sign) + "-ln|cos(" + varS + ")|";
        if (t.equals("ln(" + varS + ")")) return signPrefix(sign) + varS + "*ln(" + varS + ")-" + varS;
        if (t.equals("exp(" + varS + ")") || t.equals("e^" + varS) || t.equals("e^(" + varS + ")"))
            return signPrefix(sign) + "exp(" + varS + ")";

        // producto polinomio * función simple -> intenta reglas (por partes predefinidas)
        int mul = topOp(t, '*');
        if (mul > 0) {
            String a = t.substring(0, mul), b = t.substring(mul + 1);
            String poly = null, func = null;
            if (isPoly(a, var) && isSimpleFunc(b, var)) { poly = a; func = b; }
            else if (isPoly(b, var) && isSimpleFunc(a, var)) { poly = b; func = a; }
            if (poly != null && func != null) {
                Map<Integer,Double> map = polyToMap(poly, var);
                if (map == null) return null;
                StringBuilder sb = new StringBuilder();
                for (Map.Entry<Integer,Double> e : map.entrySet()) {
                    int n = e.getKey(); double c = e.getValue();
                    String part = integratePolyFunc(c, n, func, var); // composiciones calculadas aquí
                    if (part == null) return null;
                    sb.append(part.startsWith("-") ? part : "+" + part);
                }
                String joined = sb.toString();
                if (joined.startsWith("+")) joined = joined.substring(1);
                return signPrefix(sign) + "(" + joined + ")";
            }
        }

        // paréntesis: intenta integrar el interior
        if (t.startsWith("(") && t.endsWith(")")) {
            String inner = t.substring(1, t.length()-1);
            String res = integrateTop(inner, var);
            if (res != null) {
                if (res.endsWith(" + C")) res = res.substring(0, res.length()-4);
                return signPrefix(sign) + "(" + res + ")";
            }
        }

        // no soportado
        return null;
    }

    /**
     * integratePolyFunc
     * - Maneja integrales del tipo: c * x^n * exp(x), c * x^n * sin(x), c * x^n * cos(x)
     * - Para exp(x) usa una técnica basada en combinaciones polinomiales.
     * - Para sin/cos genera fórmulas polinómicas combinadas (combinatoria de integración por partes).
     *
     * Sección: INTEGRALES (Karla)
     */
    private static String integratePolyFunc(double coef, int n, String func, char var) {
        String varS = String.valueOf(var);
        boolean isExp = func.startsWith("exp(") || func.startsWith("e^");
        boolean isSin = func.startsWith("sin(");
        boolean isCos = func.startsWith("cos(");
        if (!isExp && !isSin && !isCos) return null;

        if (isExp) {
            // Construye coeficientes polinomiales para multiplicar por exp(x)
            double[] poly = new double[n+1];
            poly[0] = 1.0;
            for (int k = 1; k <= n; k++) {
                double[] next = new double[n+1];
                for (int i = 0; i <= n; i++) next[i] = 0;
                for (int i = 0; i <= n; i++) {
                    if (poly[i] == 0) continue;
                    if (i+1 <= n) next[i+1] += - (n - i) * poly[i];
                    next[i] += poly[i];
                }
                poly = next;
            }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i <= n; i++) {
                double a = poly[i] * coef;
                if (Math.abs(a) < 1e-12) continue;
                int exp = n - i;
                String t = (a < 0 ? "-" : "+") + fmtDouble(Math.abs(a));
                if (exp != 0) t += "*" + (exp==1 ? varS : varS + "^" + exp);
                sb.append(t);
            }
            String polyStr = sb.length()==0? "0" : sb.toString();
            if (polyStr.startsWith("+")) polyStr = polyStr.substring(1);
            return polyStr + "*exp(" + varS + ")";
        } else {
            // Manejo complejo para sin/cos con polinomio multiplicando.
            // Construye secuencias S_sin, S_cos, C_sin, C_cos por recurrencia.
            List<Map<Integer,Double>> S_sin = new ArrayList<>(), S_cos = new ArrayList<>();
            List<Map<Integer,Double>> C_sin = new ArrayList<>(), C_cos = new ArrayList<>();
            Map<Integer,Double> s_sin0 = new TreeMap<>(Collections.reverseOrder());
            Map<Integer,Double> s_cos0 = new TreeMap<>(Collections.reverseOrder());
            s_cos0.put(0, -1.0); // S0 = -cos
            S_sin.add(s_sin0); S_cos.add(s_cos0);
            Map<Integer,Double> c_sin0 = new TreeMap<>(Collections.reverseOrder());
            Map<Integer,Double> c_cos0 = new TreeMap<>(Collections.reverseOrder());
            c_sin0.put(0, 1.0); // C0 = sin
            C_sin.add(c_sin0); C_cos.add(c_cos0);
            for (int m = 1; m <= n; m++) {
                Map<Integer,Double> s_sin = new TreeMap<>(Collections.reverseOrder()), s_cos = new TreeMap<>(Collections.reverseOrder());
                s_cos.put(m, -1.0);
                Map<Integer,Double> prevC_sin = C_sin.get(m-1), prevC_cos = C_cos.get(m-1);
                for (Map.Entry<Integer,Double> en : prevC_sin.entrySet()) s_sin.put(en.getKey(), s_sin.getOrDefault(en.getKey(),0.0) + en.getValue()*m);
                for (Map.Entry<Integer,Double> en : prevC_cos.entrySet()) s_cos.put(en.getKey(), s_cos.getOrDefault(en.getKey(),0.0) + en.getValue()*m);
                S_sin.add(s_sin); S_cos.add(s_cos);

                Map<Integer,Double> c_sin = new TreeMap<>(Collections.reverseOrder()), c_cos = new TreeMap<>(Collections.reverseOrder());
                c_sin.put(m, 1.0);
                Map<Integer,Double> prevS_sin = S_sin.get(m-1), prevS_cos = S_cos.get(m-1);
                for (Map.Entry<Integer,Double> en : prevS_sin.entrySet()) c_sin.put(en.getKey(), c_sin.getOrDefault(en.getKey(),0.0) - en.getValue()*m);
                for (Map.Entry<Integer,Double> en : prevS_cos.entrySet()) c_cos.put(en.getKey(), c_cos.getOrDefault(en.getKey(),0.0) - en.getValue()*m);
                C_sin.add(c_sin); C_cos.add(c_cos);
            }
            Map<Integer,Double> finalSin = S_sin.get(n), finalCos = S_cos.get(n);
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<Integer,Double> e : finalSin.entrySet()) {
                int deg = e.getKey(); double a = e.getValue()*coef;
                if (Math.abs(a) < 1e-12) continue;
                sb.append((a<0?"-":"+")+fmtDouble(Math.abs(a)));
                if (deg!=0) sb.append("*").append(deg==1?varS:varS+"^"+deg);
                sb.append("sin(").append(varS).append(")");
            }
            for (Map.Entry<Integer,Double> e : finalCos.entrySet()) {
                int deg = e.getKey(); double a = e.getValue()*coef;
                if (Math.abs(a) < 1e-12) continue;
                sb.append((a<0?"-":"+")+fmtDouble(Math.abs(a)));
                if (deg!=0) sb.append("*").append(deg==1?varS:varS+"^"+deg);
                sb.append("cos(").append(varS).append(")");
            }
            String out = sb.toString();
            if (out.startsWith("+")) out = out.substring(1);
            return out;
        }
    }

    // -------------------- UTILIDADES --------------------

    /**
     * splitTop
     * - Divide una expresión en términos top-level considerando paréntesis.
     * - Ej: "x^2-2*x+(3+x)" -> ["+x^2","-2*x","+ (3+x)"]
     */
    private static List<String> splitTop(String expr) {
        List<String> list = new ArrayList<>();
        if (expr == null || expr.isEmpty()) return list;
        int depth = 0;
        StringBuilder cur = new StringBuilder();
        if (expr.charAt(0) != '+' && expr.charAt(0) != '-') cur.append('+'); // forzar signo si no existe
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if ((c == '+' || c == '-') && depth == 0) {
                if (cur.length() > 0 && !(cur.length()==1 && (cur.charAt(0)=='+'||cur.charAt(0)=='-'))) {
                    list.add(cur.toString());
                    cur = new StringBuilder();
                }
                cur.append(c);
            } else {
                cur.append(c);
                if (c == '(') depth++; else if (c == ')') depth = Math.max(0, depth-1);
            }
        }
        if (cur.length() > 0) list.add(cur.toString());
        List<String> out = new ArrayList<>();
        for (String t : list) if (t.length()>=2) out.add(t);
        return out;
    }

    /**
     * topOp
     * - Busca operador 'op' en nivel top (depth 0), devuelve índice o -1.
     */
    private static int topOp(String expr, char op) {
        int depth = 0;
        for (int i = 0; i < expr.length(); i++) {
            char c = expr.charAt(i);
            if (c == '(') depth++; else if (c == ')') depth--;
            else if (c == op && depth == 0) return i;
        }
        return -1;
    }

    /**
     * isPoly
     * - Comprueba si la cadena representa un polinomio en la variable dada (términos compatibles).
     */
    private static boolean isPoly(String s, char var) {
        List<String> terms = splitTop(s);
        for (String t : terms) {
            String body = t.substring(1);
            if (body.matches("([0-9]*\\.?[0-9]+)\\*?"+Pattern.quote(String.valueOf(var))+"\\^\\d+")) continue;
            if (body.matches(Pattern.quote(String.valueOf(var))+"\\^\\d+")) continue;
            if (body.matches("([0-9]*\\.?[0-9]+)\\*?"+Pattern.quote(String.valueOf(var)))) continue;
            if (body.matches(Pattern.quote(String.valueOf(var)))) continue;
            if (body.matches("[0-9]*\\.?[0-9]+")) continue;
            return false;
        }
        return true;
    }

    /**
     * isSimpleFunc
     * - Determina si s comienza con una función simple que el integrador conoce.
     */
    private static boolean isSimpleFunc(String s, char var) {
        if (s == null) return false;
        String[] ok = {"sin(", "cos(", "tan(", "exp(", "e^", "ln("};
        for (String k : ok) if (s.startsWith(k)) return true;
        return false;
    }

    /**
     * polyToMap
     * - Convierte una expresión polinómica en un mapa grado->coeficiente.
     * - Devuelve null si no puede parsear el polinomio.
     */
    private static Map<Integer,Double> polyToMap(String poly, char var) {
        Map<Integer,Double> map = new TreeMap<>(Collections.reverseOrder());
        List<String> terms = splitTop(poly);
        for (String t : terms) {
            char sign = t.charAt(0); String body = t.substring(1);
            if (body.matches("[0-9]*\\.?[0-9]+")) {
                double c = Double.parseDouble(body)*(sign=='-'?-1:1); map.put(0, map.getOrDefault(0,0.0)+c); continue;
            }
            Matcher m = Pattern.compile("([0-9]*\\.?[0-9]+)\\*?"+Pattern.quote(String.valueOf(var))+"\\^(\\d+)").matcher(body);
            if (m.matches()) { double c = Double.parseDouble(m.group(1))*(sign=='-'?-1:1); int n = Integer.parseInt(m.group(2)); map.put(n,map.getOrDefault(n,0.0)+c); continue; }
            m = Pattern.compile(Pattern.quote(String.valueOf(var))+"\\^(\\d+)").matcher(body);
            if (m.matches()) { int n = Integer.parseInt(m.group(1)); double c = (sign=='-'?-1:1); map.put(n,map.getOrDefault(n,0.0)+c); continue; }
            m = Pattern.compile("([0-9]*\\.?[0-9]+)\\*?"+Pattern.quote(String.valueOf(var))).matcher(body);
            if (m.matches()) { double c = Double.parseDouble(m.group(1))*(sign=='-'?-1:1); map.put(1,map.getOrDefault(1,0.0)+c); continue; }
            if (body.equals(String.valueOf(var))) { double c = (sign=='-'?-1:1); map.put(1,map.getOrDefault(1,0.0)+c); continue; }
            return null;
        }
        return map;
    }

    private static String signPrefix(char s) { return s=='-' ? "-" : "+"; }

    // -------------------- NORMALIZACIÓN Y SIMPLIFICACIÓN --------------------

    /**
     * normalizeFunctions
     * - Convierte sinx, cosx, tanx, lnx, expx  -> sin(x), cos(x), ...
     * - Normaliza notación de e^x a e^(x)
     */
    private static String normalizeFunctions(String s, char var) {
        if (s == null) return "";
        String varRaw = String.valueOf(var);
        String varS = Pattern.quote(varRaw);

        // patrón para sin cos tan ln exp sqrt seguidos de variable (posible sinx o sin(x))
        Pattern p = Pattern.compile("(?i)\\b(sin|cos|tan|ln|exp|sqrt)\\s*\\(?\\s*(" + varS + ")\\s*\\)?");
        Matcher m = p.matcher(s);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String fn = m.group(1).toLowerCase();
            m.appendReplacement(sb, fn + "(" + varRaw + ")");
        }
        m.appendTail(sb);
        String out = sb.toString();

        // normalizar e^x o e^(x) -> e^(x)
        out = out.replaceAll("e\\^\\(?\\s*" + varS + "\\s*\\)?", "e^(" + varRaw + ")");
        return out;
    }

    /**
     * simplify
     * - Aplicaciones básicas de simplificación textual:
     *   - normalizar signos, remover multiplicaciones por 1, eliminar paréntesis innecesarios, quitar +0/0+, etc.
     * - No es un simplificador algebraico completo, pero deja el resultado más legible.
     */
    private static String simplify(String s) {
        if (s == null) return "";
        String r = s;
        r = r.replaceAll("\\+\\+", "+").replaceAll("\\+\\-", "-").replaceAll("\\-\\+", "-").replaceAll("\\-\\-", "+");
        r = r.replaceAll("(?<![0-9\\.\\-])1\\*([a-zA-Z])", "$1");
        r = r.replaceAll("([0-9]+\\.?[0-9]*)\\*([a-zA-Z])", "$1$2");
        r = r.replaceAll("\\*\\(", "(");
        r = r.replaceAll("\\(\\)","");
        boolean changed = true;
        while (changed) {
            String before = r;
            r = r.replaceAll("\\(([^()\\+\\-\\*/^]+)\\)", "$1"); // elimina paréntesis simples
            changed = !r.equals(before);
        }
        r = r.replaceAll("\\+0(?![0-9a-zA-Z_\\(])", "");
        r = r.replaceAll("0\\+", "");
        if (r.startsWith("+")) r = r.substring(1);
        r = r.replaceAll("\\s+", " ").trim();
        return r;
    }

    // -------------------- EVALUADOR NUMÉRICO --------------------

    /**
     * eval
     * - Evalúa numéricamente la expresión expr reemplazando la variable por v.
     * - Realiza algunas normalizaciones para reconocer constantes e inserta multiplicaciones implícitas.
     * - Usa un tokenizador + toRPN + evalRPN para obtener resultado double.
     */
    private static double eval(String expr, char var, double v) throws Exception {
        if (expr == null || expr.trim().isEmpty()) throw new Exception("Empty");
        String s = expr.replaceAll("\\s+", "");
        s = s.replaceAll("(?<![a-zA-Z])e(?![a-zA-Z])", String.valueOf(Math.E)); // e constante
        s = s.replaceAll("(?<=[0-9\\)])(?=[a-zA-Z\\(])", "*"); // 2x -> 2*x
        s = s.replaceAll("(?<=[a-zA-Z0-9\\)])(?=\\()", "*"); // f(x) adjunto -> f*(x)
        s = s.replaceAll(Pattern.quote(String.valueOf(var)), "(" + Double.toString(v) + ")"); // sustituir var
        List<String> toks = tokenize(s);
        List<String> rpn = toRPN(toks);
        return evalRPN(rpn);
    }

    /**
     * tokenize
     * - Crea tokens simples (números, nombres de funciones, operadores, paréntesis).
     * - Maneja formatos científicos y palabras (sin, cos, ln, etc.)
     */
    private static List<String> tokenize(String s) {
        List<String> out = new ArrayList<>();
        int i=0;
        while (i<s.length()) {
            char c = s.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if ("()+-*/^".indexOf(c) >=0) { out.add(String.valueOf(c)); i++; continue; }
            if (Character.isDigit(c) || c=='.') {
                int j=i+1;
                while (j<s.length() && (Character.isDigit(s.charAt(j))|| s.charAt(j)=='.' || s.charAt(j)=='E' || s.charAt(j)=='e' || (s.charAt(j)=='+'||s.charAt(j)=='-'))) j++;
                out.add(s.substring(i,j)); i=j; continue;
            }
            if (Character.isLetter(c)) {
                int j=i+1;
                while (j<s.length() && Character.isLetterOrDigit(s.charAt(j))) j++;
                out.add(s.substring(i,j)); i=j; continue;
            }
            out.add(String.valueOf(c)); i++;
        }
        return out;
    }

    private static boolean isFunc(String t) {
        String u = t.toLowerCase();
        return u.equals("sin")||u.equals("cos")||u.equals("tan")||u.equals("ln")||u.equals("exp")||u.equals("sqrt");
    }
    private static boolean isNumber(String t) { return t.matches("[+-]?[0-9]+\\.?[0-9]*(?:[Ee][+-]?[0-9]+)?"); }
    private static boolean isOp(String t) { return "+-*/^".contains(t); }

    private static int prec(String op) {
        switch(op) { case "+": case "-": return 1; case "*": case "/": return 2; case "^": return 4; }
        return 0;
    }
    private static boolean rightAssoc(String op) { return "^".equals(op); }

    /**
     * toRPN
     * - Convierte tokens a notación polaca inversa (Shunting-yard).
     * - Soporta funciones, operadores binarios y unary minus ("u-").
     */
    private static List<String> toRPN(List<String> toks) {
        List<String> out = new ArrayList<>();
        Deque<String> ops = new ArrayDeque<>();
        for (int i=0;i<toks.size();i++) {
            String t = toks.get(i);
            if (isNumber(t)) out.add(t);
            else if (isFunc(t)) ops.push(t);
            else if ("(".equals(t)) ops.push(t);
            else if (")".equals(t)) {
                while(!ops.isEmpty() && !"(".equals(ops.peek())) out.add(ops.pop());
                if (!ops.isEmpty() && "(".equals(ops.peek())) ops.pop();
                if (!ops.isEmpty() && isFunc(ops.peek())) out.add(ops.pop());
            } else if (isOp(t)) {
                // manejo de signo unario
                if (t.equals("-")) {
                    String prev = i==0?"":toks.get(i-1);
                    if (i==0 || isOp(prev) || "(".equals(prev)) { ops.push("u-"); continue; }
                }
                while (!ops.isEmpty() && isOp(ops.peek()) &&
                       ((!rightAssoc(t) && prec(t) <= prec(ops.peek())) || (rightAssoc(t) && prec(t) < prec(ops.peek())))) {
                    out.add(ops.pop());
                }
                ops.push(t);
            } else out.add(t);
        }
        while (!ops.isEmpty()) out.add(ops.pop());
        return out;
    }

    /**
     * evalRPN
     * - Evalúa lista en RPN produciendo un double.
     * - Soporta operadores binarios, u- (unary minus), funciones y la constante pi.
     */
    private static double evalRPN(List<String> rpn) throws Exception {
        Deque<Double> st = new ArrayDeque<>();
        for (String t : rpn) {
            if (isNumber(t)) st.push(Double.parseDouble(t));
            else if ("u-".equals(t)) { if (st.isEmpty()) throw new Exception("u-"); st.push(-st.pop()); }
            else if (isOp(t)) {
                if (st.size()<2) throw new Exception("op");
                double b=st.pop(), a=st.pop();
                switch(t) { case "+": st.push(a+b); break; case "-": st.push(a-b); break; case "*": st.push(a*b); break; case "/": st.push(a/b); break; case "^": st.push(Math.pow(a,b)); break; }
            } else if (isFunc(t)) {
                if (st.isEmpty()) throw new Exception("fn");
                double a = st.pop();
                switch(t.toLowerCase()) { case "sin": st.push(Math.sin(a)); break; case "cos": st.push(Math.cos(a)); break; case "tan": st.push(Math.tan(a)); break; case "ln": st.push(Math.log(a)); break; case "exp": st.push(Math.exp(a)); break; case "sqrt": st.push(Math.sqrt(a)); break; default: throw new Exception("fn"); }
            } else if ("pi".equalsIgnoreCase(t)) st.push(Math.PI);
            else throw new Exception("tok:" + t);
        }
        if (st.size()!=1) throw new Exception("eval");
        return st.pop();
    }
}
