package thesis;

import java.util.HashMap;
import java.util.Map;

/** One expression grammar for enumeration and bit-vector encoding. */
final class KeyExpression {
  private KeyExpression() {}

  static String literal(long value) {
    String bits = Long.toBinaryString(value);
    return "#b"
        + "0000000000000000000000000000000000000000000000000000000000000000"
            .substring(bits.length())
        + bits;
  }

  interface Expr {
    long eval(HashMap<String, Long> vars);

    String smt(Map<String, String> vars);
  }

  private static final class ConstExpr implements Expr {
    private final long value;

    ConstExpr(long value) {
      this.value = value;
    }

    public long eval(HashMap<String, Long> vars) {
      return value;
    }

    public String smt(Map<String, String> vars) {
      return literal(value);
    }
  }

  private static final class VarExpr implements Expr {
    private final String name;

    VarExpr(String name) {
      this.name = name;
    }

    public String smt(Map<String, String> vars) {
      if (!vars.containsKey(name)) throw new IllegalArgumentException("Unbound input: " + name);
      return vars.get(name);
    }

    public long eval(HashMap<String, Long> vars) {
      Long value = vars.get(name);
      if (value == null) {
        throw new IllegalStateException("Missing variable assignment for: " + name);
      }
      return value;
    }
  }

  private static final class BinExpr implements Expr {
    private final char op;
    private final Expr left;
    private final Expr right;

    BinExpr(char op, Expr left, Expr right) {
      this.op = op;
      this.left = left;
      this.right = right;
    }

    public String smt(Map<String, String> vars) {
      String operator;
      switch (op) {
        case '+':
          operator = "bvadd";
          break;
          // This OpenSMT build lacks bvsub. Multiplication by -1 is modular negation.
        case '-':
          return "(bvadd "
              + left.smt(vars)
              + " (bvmul "
              + literal(-1)
              + " "
              + right.smt(vars)
              + "))";
        case '*':
          operator = "bvmul";
          break;
        default:
          throw new IllegalArgumentException("Unknown operator: " + op);
      }
      return "(" + operator + " " + left.smt(vars) + " " + right.smt(vars) + ")";
    }

    public long eval(HashMap<String, Long> vars) {
      long a = left.eval(vars);
      long b = right.eval(vars);
      switch (op) {
        case '+':
          return a + b;
        case '-':
          return a - b;
        case '*':
          return a * b;
        default:
          throw new IllegalStateException("Unknown operator: " + op);
      }
    }
  }

  static Expr parseRhoExpr(String rho) {
    rho = rho.trim();
    while (hasWrappingParentheses(rho)) {
      rho = rho.substring(1, rho.length() - 1).trim();
    }
    int splitIndex = findTopLevelOperation(rho);
    if (splitIndex == -1) return parseOperandExpr(rho);
    char op = rho.charAt(splitIndex);
    String left = rho.substring(0, splitIndex).trim();
    String right = rho.substring(splitIndex + 1).trim();
    return new BinExpr(op, parseRhoExpr(left), parseRhoExpr(right));
  }

  private static boolean hasWrappingParentheses(String s) {
    if (!s.startsWith("(") || !s.endsWith(")")) return false;
    int depth = 0;
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      if (c == '(') depth++;
      else if (c == ')') depth--;
      if (depth == 0 && i < s.length() - 1) return false;
    }
    return depth == 0;
  }

  private static int findTopLevelOperation(String s) {
    int depth = 0;
    for (int i = s.length() - 1; i >= 0; i--) {
      char c = s.charAt(i);
      if (c == ')') depth++;
      else if (c == '(') depth--;
      else if (depth == 0 && (c == '+' || c == '-')) {
        if (i == 0) continue;
        return i;
      }
    }
    depth = 0;
    for (int i = s.length() - 1; i >= 0; i--) {
      char c = s.charAt(i);
      if (c == ')') depth++;
      else if (c == '(') depth--;
      else if (depth == 0 && c == '*') return i;
    }
    return -1;
  }

  private static Expr parseOperandExpr(String s) {
    s = s.trim();
    if (s.matches("-?\\d+")) return new ConstExpr(Long.parseLong(s));
    if (s.matches("[A-Za-z_][A-Za-z0-9_]*")) return new VarExpr(s);
    throw new IllegalArgumentException("Could not parse rho operand: " + s);
  }
}
