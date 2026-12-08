package org.flasck.flas.compiler.jsgen.form;

import org.flasck.flas.compiler.jsgen.creators.JVMCreationContext;
import org.zinutils.bytecode.IExpr;
import org.zinutils.bytecode.mock.IndentWriter;

public class JSBox implements JSExpr {
	private final JSExpr expr;

	public JSBox(JSExpr expr) {
		this.expr = expr;
	}
	
	@Override
	public void write(IndentWriter w) {
		expr.write(w);
	}

	@Override
	public String asVar() {
		return expr.asVar();
	}

	@Override
	public void generate(JVMCreationContext jvm) {
		expr.generate(jvm);
		IExpr v = jvm.stmt(expr);
		IExpr box = jvm.method().box(v);
		jvm.local(this, box);
	}
	
	@Override
	public boolean equals(Object obj) {
		return obj instanceof JSBox && ((JSBox)obj).expr.equals(expr);
	}
	
	@Override
	public int hashCode() {
		return expr.hashCode();
	}
	
	@Override
	public String toString() {
		return "JSBox[" + expr + "]";
	}
}
