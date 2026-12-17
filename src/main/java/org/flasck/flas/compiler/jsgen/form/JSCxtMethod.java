package org.flasck.flas.compiler.jsgen.form;

import org.flasck.flas.compiler.jsgen.creators.JVMCreationContext;
import org.flasck.jvm.J;
import org.zinutils.bytecode.IExpr;
import org.zinutils.bytecode.NewMethodDefiner;
import org.zinutils.bytecode.mock.IndentWriter;

public class JSCxtMethod implements JSExpr {
	private final String toCall;
	private final JSExpr[] args;

	public JSCxtMethod(String toCall, JSExpr... args) {
		this.toCall = toCall;
		this.args = args;
	}

	@Override
	public void write(IndentWriter w) {
		w.print("_cxt.");
		w.print(toCall);
		String sep = "(";
		for (JSExpr e : args) {
			w.print(sep);
			sep = ", ";
			w.print(e.asVar());
		}
		w.print(")");
	}

	@Override
	public String asVar() {
		throw new RuntimeException("This should be wrapped in a JSLocal or JSThis");
	}

	@Override
	public void generate(JVMCreationContext jvm) {
		NewMethodDefiner md = jvm.method();
		IExpr[] grp = new IExpr[args.length];
		for (int i=0;i<args.length;i++) {
			JSExpr ai = args[i];
			grp[i] = jvm.arg(ai);
		}
		IExpr val = md.callInterface(J.OBJECT, jvm.cxt(), toCall, md.arrayOf(J.OBJECT, grp));
		jvm.local(this, val);
	}
}
