"""SymPy 计算：式子由 Editor.sympy() 生成"""
import ast

from sympy.matrices.exceptions import NonInvertibleMatrixError, ShapeError
from sympy.matrices.matrixbase import MatrixBase
from sympy import (
    nan, zoo,
    Abs, E, I, Integer, Integral, Limit, Matrix, Mod, Poly, Product, Rational, S, Sum,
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


def _text(v):
    s = str(v)
    for a, b in (
        ("**", "^"), ("exp(1)", "e"), ("zoo", "∞"), ("oo", "∞"), ("pi", "π"),
        ("sqrt", "√"), ("log(", "ln("), ("*", "·"), ("-", "−"),
    ):
        s = s.replace(a, b)
    s = s.replace("exp(", "e^(").replace("E^", "e^")
    import re
    s = re.sub(r"\bE\b", "e", s)
    return re.sub(r"\bI\b", "i", s)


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
    return "(" + t + ")" if t.startswith("−") or " " in t else t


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


def steps(expr):
    """矩阵运算的过程，一行一步"""
    out = []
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


def solve_equation(left, right):
    try:
        f = eval(left) - eval(right)
        x, y = Symbol("x"), Symbol("y")
        head = ""
        if x in f.free_symbols and y in f.free_symbols:
            f = f.subs(y, 0)
            head = "令 y=0："
        v = _var(f)
        f = simplify(f)
        top = f.as_numer_denom()[0].expand()
        if top.could_extract_minus_sign():
            top = -top
        lines = [head + _text(top) + " = 0"]
        if v not in top.free_symbols:
            lines.append("任意值都是解" if top == 0 else "无解")
            return "\n".join(lines)
        if top.is_polynomial(v) and Poly(top, v).degree() == 2:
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
            if numeric is not None and (len(exact) > 60 or (r.has(I) and numeric.is_real)):
                lines.append(name + " ≈ " + _text(numeric))
            else:
                lines.append(name + " = " + exact)
                if numeric is not None and not all(p.is_rational for p in r.as_real_imag()):
                    lines.append("    ≈ " + _text(numeric))
        return "\n".join(lines)
    except Exception:
        return "暂时解不出"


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
        sols = solve(eqs, names, dict=True)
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
                if numeric is not None and (len(_text(r)) > 60 or (r.has(I) and numeric.is_real)):
                    lines.append(_text(v) + " ≈ " + _text(numeric))
                else:
                    lines.append(_text(v) + " = " + _text(r) + ("" if numeric is None or r.is_rational else "  ≈ " + _text(numeric)))
        return "\n".join(lines)
    except Exception:
        return "暂时解不出"
