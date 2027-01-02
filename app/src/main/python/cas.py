"""SymPy 计算：式子由 Editor.sympy() 生成"""
import ast

from sympy.solvers.inequalities import solve_univariate_inequality

from sympy.printing.str import StrPrinter

from sympy.matrices.exceptions import NonInvertibleMatrixError, ShapeError
from sympy.matrices.matrixbase import MatrixBase
from sympy import (
    exp,
    Dummy,
    nan, zoo, FiniteSet, Intersection, Union,
    Abs, E, Float, I, Integer, Integral, Limit, Matrix, Mod, Poly, Product, Rational, S, Sum,
    Symbol, acos, asin, atan, binomial, cos, diff, factorial, factorial2, ff, gcd,
    integrate, lcm, limit, log, oo, pi, product, root, simplify, sin, solve, sqrt,
    summation, tan,
)


def _var(f):
    free = getattr(f, "free_symbols", set())
    for name in ("x", "t"):
        if Symbol(name) in free:
            return Symbol(name)
    return sorted(free, key=str)[0] if free else Symbol("x")


def D(f):
    return diff(f, _var(f))


def INT(f):
    return integrate(f, _var(f))


def DI(f, a, b):
    return integrate(f, (_var(f), a, b))


def SUM(f, v, a, b):
    return summation(f, (v if v is not None else _var(f), a, b))


def PRODUCT(f, v, a, b):
    return product(f, (v if v is not None else _var(f), a, b))


def LIM(f, v, a):
    return limit(f, v if v is not None else _var(f), a)


def _frac(n, d):
    return "⟦F¦" + n + "¦" + d + "⟧"


class _Printer(StrPrinter):
    """教科书写法：分数、根号用记号交给界面画，乘号省略"""

    def _print_Rational(self, r):
        if r.q == 1:
            return str(r.p).replace("-", "−")
        return ("−" if r.p < 0 else "") + _frac(str(abs(r.p)), str(r.q))

    _print_Half = _print_Rational

    def _print_Integer(self, r):
        return str(r.p).replace("-", "−")

    def _print_Add(self, expr, order=None):
        out = ""
        for t in self._as_ordered_terms(expr, order=order):
            s = self._print(t)
            if not out:
                out = s
            elif s.startswith("−"):
                out += " − " + s[1:]
            else:
                out += " + " + s
        return out

    def _factor(self, x, alone):
        s = self._print(x)
        return "(" + s + ")" if x.is_Add and not alone else s

    def _product(self, factors):
        if not factors:
            return "1"
        out = ""
        for x in factors:
            s = self._factor(x, len(factors) == 1)
            if out and s[0].isdigit():
                out += "×"
            # 数字后面紧跟分数会看成带分数
            elif out and s.startswith("⟦F") and out[-1].isdigit():
                out += "×"
            out += s
        return out

    def _print_Mul(self, expr):
        c, _ = expr.as_coeff_Mul()
        sign = ""
        if c.is_negative:
            sign, expr = "−", -expr
        if not expr.is_Mul:
            return sign + self._print(expr)
        num, den = [], []
        for f in expr.as_ordered_factors():
            if f.is_Rational and not f.is_Integer:
                if f.p != 1:
                    num.append(Integer(f.p))
                den.append(Integer(f.q))
            elif f.is_Pow and f.exp.is_Rational and f.exp.is_negative:
                den.append(f.base ** -f.exp)
            else:
                num.append(f)
        if den:
            return sign + _frac(self._product(num), self._product(den))
        return sign + self._product(num)

    def _print_Pow(self, expr, rational=False):
        b, e = expr.base, expr.exp
        if e == S.Half:
            return "⟦R¦" + self._print(b) + "⟧"
        if e.is_Rational and e.is_negative:
            return _frac("1", self._print(b ** -e))
        base = self._print(b)
        if b.is_Add or b.is_Mul or b.is_Pow or (b.is_Number and (b.is_negative or not b.is_Integer)):
            base = "(" + base + ")"
        if e.is_Rational and not e.is_Integer:
            x = f"({e.p}/{e.q})"
        else:
            x = self._print(e)
            if not ((e.is_Integer and e >= 0) or e.is_Symbol):
                x = "(" + x + ")"
        return base + "^" + x

    def _print_log(self, expr):
        return "ln(" + self._print(expr.args[0]) + ")"

    def _print_exp(self, expr):
        x = self._print(expr.args[0])
        return "e" if x == "1" else "e^(" + x + ")"

    def _print_Abs(self, expr):
        return "|" + self._print(expr.args[0]) + "|"

    def _print_Exp1(self, expr):
        return "e"

    def _print_Pi(self, expr):
        return "π"

    def _print_ImaginaryUnit(self, expr):
        return "i"

    def _print_Infinity(self, expr):
        return "∞"

    def _print_NegativeInfinity(self, expr):
        return "−∞"

    def _print_ComplexInfinity(self, expr):
        return "∞"


def _text(v):
    s = _Printer().doprint(v)
    return s.replace("**", "^").replace("-", "−").replace("*", "×")


def _approx(v):
    if getattr(v, "free_symbols", True) or v.is_rational or not v.is_finite:
        return ""
    return "\n≈ " + _text(v.evalf(12))


def _vectors(a, b):
    return (isinstance(a, MatrixBase) and isinstance(b, MatrixBase)
            and a.shape == b.shape and 1 in a.shape and max(a.shape) > 1)


def _cross(a, b):
    """×：两个向量做叉积（二维的结果是一个数），其余按普通乘法"""
    if _vectors(a, b):
        if len(a) == 3:
            return a.cross(b)
        if len(a) == 2:
            return a[0] * b[1] - a[1] * b[0]
    return a * b


def _dot(a, b):
    """•：两个向量做点积，其余按普通乘法"""
    return a.dot(b) if _vectors(a, b) else a * b


def _abs(a):
    """矩阵外面的绝对值号是行列式"""
    return a.det() if isinstance(a, MatrixBase) else Abs(a)


class _MatrixOps(ast.NodeTransformer):
    def visit_BinOp(self, node):
        self.generic_visit(node)
        name = {ast.Mult: "_dot", ast.MatMult: "_cross"}.get(type(node.op))
        if name is None:
            return node
        return ast.Call(ast.Name(name, ast.Load()), [node.left, node.right], [])

    def visit_Name(self, node):
        return ast.Name("_abs", node.ctx) if node.id == "Abs" else node


def _matrix(expr):
    try:
        tree = ast.fix_missing_locations(_MatrixOps().visit(ast.parse(expr, mode="eval")))
        v = eval(compile(tree, "<matrix>", "eval"))
        if not isinstance(v, MatrixBase):
            v = simplify(v)
            return _text(v) + _approx(v)
        if v.has(zoo) or v.has(nan):
            return "无法求出"
        rows = ["  ".join(_text(simplify(x)) for x in v.row(i)) for i in range(v.rows)]
        return "\n" + "\n".join(rows)
    except ShapeError:
        return "矩阵维数不匹配"
    except NonInvertibleMatrixError:
        return "矩阵不可逆"
    except Exception:
        return ""


def _s(x):
    return _text(simplify(x))


def _p(x):
    """算式里的一项：负数和多项式加括号"""
    t = _s(x)
    x = simplify(x)
    return "(" + t + ")" if t.startswith("−") or x.is_Add else t


def _show(m):
    return ["[ " + "  ".join(_s(x) for x in m.row(i)) + " ]" for i in range(m.rows)]


def _mul_steps(a, b, c, out):
    out.append("矩阵乘法：左边的行 × 右边的列")
    for i in range(c.rows):
        for j in range(c.cols):
            terms = " + ".join(_p(a[i, k]) + "×" + _p(b[k, j]) for k in range(a.cols))
            out.append(f"第{i + 1}行×第{j + 1}列 = {terms} = {_s(c[i, j])}")


def _each(c, term, out):
    for i in range(c.rows):
        for j in range(c.cols):
            out.append(f"({i + 1},{j + 1})：{term(i, j)} = {_s(c[i, j])}")


def _eliminate(m, n, full, out):
    """化成上三角（full 时化成单位阵），返回化好的矩阵和行交换次数"""
    m = m.as_mutable()
    swaps = 0
    for k in range(n):
        pivot = next((i for i in range(k, m.rows) if simplify(m[i, k]) != 0), None)
        if pivot is None:
            out.append(f"第{k + 1}列没有非零主元")
            return None, swaps
        ops = []
        if pivot != k:
            m.row_swap(k, pivot)
            swaps += 1
            ops.append(f"交换第{k + 1}、{pivot + 1}行")
        if full and simplify(m[k, k]) != 1:
            d = m[k, k]
            for j in range(m.cols):
                m[k, j] = simplify(m[k, j] / d)
            ops.append(f"第{k + 1}行 ÷ {_p(d)}")
        for i in range(0 if full else k + 1, m.rows):
            f = simplify(m[i, k] / m[k, k])
            if i == k or f == 0:
                continue
            for j in range(m.cols):
                m[i, j] = simplify(m[i, j] - f * m[k, j])
            sign, g = ("+", -f) if f.could_extract_minus_sign() else ("−", f)
            ops.append(f"第{i + 1}行 {sign} {_p(g)}×第{k + 1}行")
        if ops:
            out.append("；".join(ops))
            if full:
                out.extend("[ " + "  ".join(_s(x) for x in m[i, :n]) + " | "
                           + "  ".join(_s(x) for x in m[i, n:]) + " ]" for i in range(m.rows))
            else:
                out.extend(_show(m))
    return m, swaps


def _det_steps(a, out):
    n = a.rows
    if a.cols != n:
        raise ShapeError()
    v = simplify(a.det())
    if n == 2:
        out.append("二阶行列式：ad − bc")
        out.append(f"{_p(a[0, 0])}×{_p(a[1, 1])} − {_p(a[0, 1])}×{_p(a[1, 0])} = {_s(v)}")
    elif n > 2:
        out.append(f"{n}阶行列式：消元化成上三角")
        m, swaps = _eliminate(a, n, False, out)
        if m is not None:
            diag = "×".join(_p(m[i, i]) for i in range(n))
            if swaps:
                out.append(f"换行{swaps}次，乘 (−1)^{swaps}")
            out.append(f"行列式 = {'−' if swaps % 2 else ''}对角线乘积 {diag} = {_s(v)}")
        else:
            out.append("行列式 = 0")
    return v


def _inv_steps(a, out):
    n = a.rows
    if a.cols != n:
        raise ShapeError()
    if simplify(a.det()) == 0:
        out.append("行列式 = 0，没有逆矩阵")
        raise NonInvertibleMatrixError()
    v = a.inv().applyfunc(simplify)
    if n == 2:
        d = simplify(a.det())
        out.append("二阶逆矩阵：[d −b；−c a] ÷ (ad − bc)")
        out.append(f"ad − bc = {_p(a[0, 0])}×{_p(a[1, 1])} − {_p(a[0, 1])}×{_p(a[1, 0])} = {_s(d)}")
        out.append(f"[d −b；−c a] ÷ {_p(d)} =")
    else:
        out.append("逆矩阵：[A | E] 做行变换化成 [E | 逆]")
        _eliminate(a.row_join(Matrix.eye(n)), n, True, out)
        out.append("右半部分就是逆矩阵：")
    out.extend(_show(v))
    return v


def _apply(op, a, b, out):
    am, bm = isinstance(a, MatrixBase), isinstance(b, MatrixBase)
    if op in (ast.Mult, ast.MatMult):
        if _vectors(a, b):
            if op is ast.Mult:
                v = a.dot(b)
                terms = " + ".join(_p(x) + "×" + _p(y) for x, y in zip(a, b))
                out.append(f"点积：{terms} = {_s(v)}")
                return v
            v = _cross(a, b)
            if len(a) == 3:
                out.append("叉积：")
                for i, (j, k) in enumerate(((1, 2), (2, 0), (0, 1))):
                    out.append(f"第{i + 1}个 = {_p(a[j])}×{_p(b[k])} − {_p(a[k])}×{_p(b[j])} = {_s(v[i])}")
                return v
            if len(a) == 2:
                out.append(f"叉积：{_p(a[0])}×{_p(b[1])} − {_p(a[1])}×{_p(b[0])} = {_s(v)}")
                return v
        v = a * b
        if am and bm:
            _mul_steps(a, b, v, out)
        elif am or bm:
            m, k = (a, b) if am else (b, a)
            out.append("数乘：每个元素乘 " + _s(k))
            _each(v, lambda i, j: _p(k) + "×" + _p(m[i, j]), out)
        return v
    if op in (ast.Add, ast.Sub):
        v = a + b if op is ast.Add else a - b
        if am and bm:
            sign = "+" if op is ast.Add else "−"
            out.append("对应位置相加" if op is ast.Add else "对应位置相减")
            _each(v, lambda i, j: f"{_p(a[i, j])} {sign} {_p(b[i, j])}", out)
        return v
    if op is ast.Div:
        return a / b
    if op is ast.Pow:
        if am and b == -1:
            return _inv_steps(a, out)
        if am and b.is_integer and 2 <= b <= 5:
            v = a
            for n in range(2, int(b) + 1):
                out.append(f"算 {n} 次方")
                c = v * a
                _mul_steps(v, a, c, out)
                v = c
            return v
        return a ** b
    raise ValueError(op)


def _walk(node, out):
    if isinstance(node, ast.BinOp):
        a = _walk(node.left, out)
        b = _walk(node.right, out)
        return _apply(type(node.op), a, b, out)
    if isinstance(node, ast.UnaryOp):
        v = _walk(node.operand, out)
        return -v if isinstance(node.op, ast.USub) else v
    if isinstance(node, ast.Call) and node.func.id != "Matrix":
        args = [_walk(x, out) for x in node.args]
        if node.func.id == "Abs" and isinstance(args[0], MatrixBase):
            return _det_steps(args[0], out)
        return globals()[node.func.id](*args)
    return eval(compile(ast.Expression(node), "<steps>", "eval"))


def _diff_steps(f, x, out, depth=0):
    """按求导法则一层层写出过程，返回导数"""
    d = diff(f, x)
    v = _text(x)

    def head(g):
        return "(" + _text(g) + ")′"

    def sub(g):
        return _diff_steps(g, x, out, depth + 1)

    if x not in f.free_symbols:
        if depth == 0:
            out.append(f"常数的导数是 0：{head(f)} = 0")
        return d
    if f == x:
        if depth == 0:
            out.append(f"{head(f)} = 1")
        return d
    if depth > 6:
        return d
    if f.is_Add:
        out.append("和差法则：逐项求导 " + head(f))
        for t in f.as_ordered_terms():
            sub(t)
    elif f.is_Mul:
        c, rest = f.as_independent(x, as_Add=False)
        num, den = rest.as_numer_denom()
        if c != 1:
            out.append(f"常数因子提出来：{head(f)} = {_text(c)}×{head(rest)}")
            sub(rest)
        elif den != 1 and x in den.free_symbols and num != 1:
            out.append("商的法则：(u/v)′ = (u′v − uv′)/v^2")
            out.append(f"u = {_text(num)}，v = {_text(den)}")
            sub(num)
            sub(den)
        else:
            a, b = f.as_ordered_factors()[0], f / f.as_ordered_factors()[0]
            out.append("乘积法则：(uv)′ = u′v + uv′")
            out.append(f"u = {_text(a)}，v = {_text(b)}")
            sub(a)
            sub(b)
    elif f.is_Pow:
        b, e = f.base, f.exp
        if x not in e.free_symbols:
            out.append(f"幂函数：(u^n)′ = n·u^(n−1)·u′，u = {_text(b)}，n = {_text(e)}")
            if b != x:
                sub(b)
        elif x not in b.free_symbols:
            out.append(f"指数函数：(a^u)′ = a^u·ln(a)·u′，a = {_text(b)}，u = {_text(e)}")
            if e != x:
                sub(e)
        else:
            g = e * log(b)
            out.append(f"底数和指数都含 {v}，用对数求导：设 y = {_text(f)}")
            out.append(f"两边取 ln：ln(y) = {_text(g)}")
            out.append(f"两边对 {v} 求导，左边是 y′/y，右边是 {head(g)}")
            dg = sub(g)
            out.append(f"所以 y′ = y×({_text(dg)})")
    elif len(f.args) == 1:
        u = f.args[0]
        t = Symbol("u")
        outer = diff(f.func(t), t)
        out.append(f"基本公式：({_text(f.func(t))})′ = {_text(outer)}")
        if u != x:
            out.append(f"链式法则：u = {_text(u)}，结果再乘 u′")
            sub(u)
    out.append(f"{head(f)} = {_text(simplify(d))}")
    return d


def _derivative_steps(expr):
    out = []
    for node in ast.walk(ast.parse(expr, mode="eval")):
        if isinstance(node, ast.Call) and getattr(node.func, "id", "") == "D":
            f = eval(compile(ast.Expression(node.args[0]), "<d>", "eval"))
            _diff_steps(f, _var(f), out)
    return "\n".join(out)


def steps(expr):
    """矩阵运算、求导的过程，一行一步"""
    out = []
    if "Matrix(" not in expr:
        try:
            return _derivative_steps(expr) or "没有需要计算的步骤"
        except Exception:
            return "这一步写不出过程"
    try:
        _walk(ast.parse(expr, mode="eval").body, out)
    except ShapeError:
        out.append("矩阵维数不匹配")
    except NonInvertibleMatrixError:
        if not out:
            out.append("矩阵不可逆")
    except Exception:
        out.append("这一步写不出过程")
    return "\n".join(out) or "没有需要计算的步骤"


def POLAR(r, t):
    """极坐标 r∠t 换成 a+bi"""
    return r * cos(t) + r * sin(t) * I


def run(expr):
    if "Matrix(" in expr:
        return _matrix(expr)
    try:
        indefinite = expr.startswith("INT(")
        v = eval(expr)
        if v.has(Integral, Sum, Limit):
            return "无法求出"
        # 极坐标保持 a+bi 的写法，不让化简成指数形式
        v = v.expand() if "POLAR(" in expr else simplify(v)
        s = _text(v)
        if len(s) > 4000:
            return "结果过大"
        return s + (" + C" if indefinite else "") + _approx(v)
    except Exception:
        return ""


def _named(name, roots):
    sub = "₁₂₃₄₅₆₇₈"
    return [name + (sub[i] if len(roots) > 1 else "") + " = " + _text(r) for i, r in enumerate(roots[:8])]


def _curve(f, x, y):
    """含 x、y 的方程：解出 y，再给与 x 轴的交点"""
    lines = []
    try:
        lines += _named("y", solve(f, y))
    except Exception:
        pass
    try:
        roots = solve(f.subs(y, 0), x)
        if roots:
            lines += ["与 x 轴交点（y=0）："] + _named("x", roots)
    except Exception:
        pass
    return "\n".join(lines) or "暂时解不出"


def _single_log(f, v):
    """只含一个 ln(a·v+b) 且对它是一次时直接反解；solve 遇到嵌套对数的系数会算不完"""
    logs = [a for a in f.atoms(log) if v in a.free_symbols]
    if len(logs) != 1:
        return None
    u = Dummy("u")
    g = f.subs(logs[0], u)
    inner = logs[0].args[0]
    if v in g.free_symbols or g.free_symbols - {u} or not g.is_polynomial(u) or Poly(g, u).degree() != 1:
        return None
    if not inner.is_polynomial(v) or Poly(inner, v).degree() != 1:
        return None
    a, b = Poly(g, u).all_coeffs()
    c, d = Poly(inner, v).all_coeffs()
    return [(exp(-b / a) - d) / c]


def solve_equation(left, right):
    try:
        f = eval(left) - eval(right)
        x, y = Symbol("x"), Symbol("y")
        if x in f.free_symbols and y in f.free_symbols:
            return _curve(f, x, y)
        v = _var(f)
        nested = any(a.args[0].has(log) for a in f.atoms(log))
        direct = _single_log(f, v) if nested else None
        if direct:
            value = direct[0].evalf(12)
            exact = _text(direct[0])
            head = [_text(v) + " = " + exact] if len(exact) <= 90 else []
            return "\n".join(head + [_text(v) + " ≈ " + _text(value)])
        f = simplify(f)
        top = f.as_numer_denom()[0].expand()
        if top.could_extract_minus_sign():
            top = -top
        symbolic = bool(top.free_symbols - {v})
        lines = [] if symbolic else [_text(top) + " = 0"]
        if v not in top.free_symbols:
            lines.append("任意值都是解" if top == 0 else "无解")
            return "\n".join(lines)
        if not symbolic and top.is_polynomial(v) and Poly(top, v).degree() == 2:
            a, b, c = Poly(top, v).all_coeffs()
            lines.append("Δ = " + _text(simplify(b * b - 4 * a * c)))
        roots = solve(f, v)
        if not roots:
            lines.append("无解")
        for i, r in enumerate(roots[:12]):
            name = _text(v) + (str(i + 1).translate(str.maketrans("0123456789", "₀₁₂₃₄₅₆₇₈₉")) if len(roots) > 1 else "")
            exact = _text(r)
            # 三次、四次方程的根式解太长时只给近似值
            numeric = r.evalf(12, chop=True) if not r.free_symbols else None
            # 根式太长，或实根却要用虚数表示时，只给近似值
            if numeric is not None and (len(exact) > 90 or (r.has(I) and numeric.is_real)):
                lines.append(name + " ≈ " + _text(numeric))
            else:
                lines.append(name + " = " + exact)
                if numeric is not None and not all(p.is_rational for p in r.as_real_imag()):
                    lines.append("    ≈ " + _text(numeric))
        return "\n".join(lines)
    except Exception:
        return "暂时解不出"


_OPS = {">": ">", "<": "<", "⩾": "⩾", "⩽": "⩽"}
_FLIP = {">": "<", "<": ">", "⩾": "⩽", "⩽": "⩾"}


def _isolate(e, op, v):
    """把 e op 0 写成 v op' 界，e 对 v 不是一次或系数不是数时返回 None"""
    if not e.is_polynomial(v) or Poly(e, v).degree() != 1:
        return None
    c = e.coeff(v)
    if not c.is_number or c == 0:
        return None
    return (op if c > 0 else _FLIP[op]), simplify(-(e - c * v) / c)


def _span(v, s):
    """一元解集的写法"""
    if s == S.EmptySet:
        return "无解"
    if s == S.Reals:
        return str(v) + " 取任意实数"
    if isinstance(s, Union):
        return " 或 ".join(_span(v, a) for a in s.args)
    if isinstance(s, FiniteSet):
        return " 或 ".join(str(v) + " = " + _text(a) for a in s)
    lo, hi = s.start, s.end
    low = "<" if s.left_open else "⩽"
    high = "<" if s.right_open else "⩽"
    if lo == -oo:
        return f"{v} {high} {_text(hi)}"
    if hi == oo:
        return f"{v} {'>' if s.left_open else '⩾'} {_text(lo)}"
    return f"{_text(lo)} {low} {v} {high} {_text(hi)}"


def _one_var(v, items):
    real = Symbol(str(v), real=True)
    total = S.Reals
    for e, op in items:
        e = e.subs(v, real)
        rel = {">": e > 0, "<": e < 0, "⩾": e >= 0, "⩽": e <= 0}[op]
        if rel is S.true:
            continue
        if rel is S.false:
            return "无解"
        total = Intersection(total, solve_univariate_inequality(rel, real, relational=False))
    return _span(v, total)


def _pieces(lows, highs, xs, x, y):
    """y 的下界、上界都是一次式时，按 x 分段写出取值范围"""
    lines = [b for b in lows + highs]
    cuts = set()
    for i, (a, _) in enumerate(lines):
        for b, _ in lines[i + 1:]:
            if a != b:
                cuts.update(solve(a - b, x))
    for _, bound in xs:
        cuts.add(bound)
    cuts = sorted(cuts, key=lambda c: float(c))
    edges = [-oo] + cuts + [oo]
    parts = []
    for left, right in zip(edges, edges[1:]):
        if left == -oo and right == oo:
            mid = S.Zero
        elif left == -oo:
            mid = right - 1
        elif right == oo:
            mid = left + 1
        else:
            mid = (left + right) / 2
        if not all(bool({">": mid > b, "<": mid < b, "⩾": mid >= b, "⩽": mid <= b}[op]) for op, b in xs):
            continue
        low = max(lows, key=lambda t: t[0].subs(x, mid)) if lows else None
        high = min(highs, key=lambda t: t[0].subs(x, mid)) if highs else None
        if low and high and low[0].subs(x, mid) >= high[0].subs(x, mid):
            continue
        if low and high:
            a = "⩽" if low[1] == "⩾" else "<"
            text = f"{_text(low[0])} {a} y {high[1]} {_text(high[0])}"
        elif low:
            text = f"y {low[1]} {_text(low[0])}"
        elif high:
            text = f"y {high[1]} {_text(high[0])}"
        else:
            text = "y 取任意实数"
        if parts and parts[-1][2] == text and parts[-1][1] == left:
            parts[-1][1] = right
        else:
            parts.append([left, right, text])
    def holds(px):
        """分段端点处是否还有解"""
        ok = {">": lambda a, b: a > b, "<": lambda a, b: a < b, "⩾": lambda a, b: a >= b, "⩽": lambda a, b: a <= b}
        if not all(bool(ok[op](px, b)) for op, b in xs):
            return False
        lo = [(b.subs(x, px), op) for b, op in lows]
        hi = [(b.subs(x, px), op) for b, op in highs]
        if not lo or not hi:
            return True
        a, b = max(v for v, _ in lo), min(v for v, _ in hi)
        if a < b:
            return True
        return a == b and all(op == "⩾" for v, op in lo if v == a) and all(op == "⩽" for v, op in hi if v == b)

    out = []
    for left, right, text in parts:
        if left == -oo and right == oo:
            out.append(text)
        elif left == -oo:
            out.append(f"x {'⩽' if holds(right) else '<'} {_text(right)} 时：{text}")
        elif right == oo:
            out.append(f"x {'⩾' if holds(left) else '>'} {_text(left)} 时：{text}")
        else:
            a = "⩽" if holds(left) else "<"
            b = "⩽" if holds(right) else "<"
            out.append(f"{_text(left)} {a} x {b} {_text(right)} 时：{text}")
    return out or ["无解"]


def solve_inequalities(*parts):
    """parts 依次是每个不等式的左边、不等号、右边"""
    try:
        items = [(simplify(eval(parts[i]) - eval(parts[i + 2])), _OPS[parts[i + 1]]) for i in range(0, len(parts), 3)]
        x, y = Symbol("x"), Symbol("y")
        used = set().union(*[e.free_symbols for e, _ in items])
        if used - {x, y}:
            return "含字母系数的不等式暂时解不了"
        if len(used) < 2:
            v = next(iter(used), x)
            return _one_var(v, items)
        lows, highs, xs, lines, linear = [], [], [], [], True
        for e, op in items:
            v = y if y in e.free_symbols else x
            got = _isolate(e, op, v)
            if got is None:
                return "只能解一次不等式组，看图像"
            op2, bound = got
            lines.append(f"{v} {op2} {_text(bound)}")
            if v == x:
                xs.append((op2, bound))
                continue
            if bound.free_symbols and (not bound.is_polynomial(x) or Poly(bound, x).degree() != 1):
                linear = False
            (lows if op2 in (">", "⩾") else highs).append((bound, op2))
        if not linear:
            return "\n".join(lines)
        answer = _pieces(lows, highs, xs, x, y)
        if len(items) > 1:
            answer = ["化简："] + lines + ["解集："] + answer
        return "\n".join(answer)
    except Exception:
        return "暂时解不出"


def _real_system(eqs, names):
    """solve 解不出时：两个方程消去 y，对 x 数值找实根"""
    x, y = Symbol("x"), Symbol("y")
    if len(eqs) != 2 or set(names) != {x, y}:
        return None
    for i in (0, 1):
        e = eqs[i]
        if not (e.is_polynomial(y) and Poly(e, y).degree() == 1 and e.coeff(y).is_number):
            continue
        c = e.coeff(y)
        f = -(e - c * y) / c
        g = eqs[1 - i].subs(y, f)
        if g.free_symbols != {x}:
            return None

        def at(t):
            try:
                v = complex(g.evalf(20, subs={x: t}))
            except Exception:
                return None
            return v.real if abs(v.imag) < 1e-12 and v.real == v.real else None

        # 正负两侧按对数间隔取点，靠近 0 处也能取到
        side = [10 ** (k / 40) for k in range(-320, 81)]
        pts = sorted([-t for t in side] + [0] + side)
        roots, prev = [], None
        for t in pts:
            v = at(t)
            if v is None:
                prev = None
                continue
            r = None
            if v == 0:
                r = t
            elif prev and prev[1] * v < 0:
                a, b, va = prev[0], t, prev[1]
                for _ in range(60):
                    m = (a + b) / 2
                    vm = at(m)
                    if vm is None:
                        break
                    if va * vm <= 0:
                        b = m
                    else:
                        a, va = m, vm
                m = (a + b) / 2
                # 跨过间断点的变号不算根
                if at(m) is not None and abs(at(m)) < 1e-6:
                    r = m
            if r is not None and not any(abs(r - s) < 1e-9 * max(1, abs(r)) for s in roots):
                roots.append(r)
            prev = (t, v)
        if not roots:
            return "无实数解"
        lines = []
        for k, r in enumerate(roots[:8]):
            if len(roots) > 1:
                lines.append("第 " + str(k + 1) + " 组")
            yv = f.evalf(12, subs={x: r}, chop=True)
            lines.append("x ≈ " + _text(Float(r, 15).evalf(10)))
            lines.append("y ≈ " + _text(yv.evalf(10)))
        return "\n".join(lines)
    return None


def solve_system(*sides):
    """sides 依次是每个方程的左、右两边"""
    try:
        eqs = [simplify(eval(sides[i]) - eval(sides[i + 1])) for i in range(0, len(sides), 2)]
        if any(e != 0 and not e.free_symbols for e in eqs):
            return "无解"
        names = sorted(set().union(*[e.free_symbols for e in eqs]), key=lambda s: ("xyz".find(str(s)) % 100, str(s)))
        # 有 x、y 时其余字母当作系数，只解 x、y
        names = [s for s in names if str(s) in ("x", "y", "z")] or names
        if not names:
            return "任意值都是解"
        try:
            sols = solve(eqs, names, dict=True)
        except NotImplementedError:
            return _real_system(eqs, names) or "暂时解不出"
        if not sols:
            return "无解"
        lines = []
        for i, sol in enumerate(sols[:8]):
            if len(sols) > 1:
                lines.append("第 " + str(i + 1) + " 组")
            for v in names:
                if v not in sol:
                    continue
                r = sol[v]
                numeric = r.evalf(12, chop=True) if not r.free_symbols else None
                if numeric is not None and (len(_text(r)) > 90 or (r.has(I) and numeric.is_real)):
                    lines.append(_text(v) + " ≈ " + _text(numeric))
                else:
                    lines.append(_text(v) + " = " + _text(r) + ("" if numeric is None or r.is_rational else "  ≈ " + _text(numeric)))
        return "\n".join(lines)
    except Exception:
        return "暂时解不出"
