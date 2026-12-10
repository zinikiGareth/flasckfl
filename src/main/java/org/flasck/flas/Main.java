package org.flasck.flas;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.flasck.flas.blockForm.InputPosition;
import org.flasck.flas.compiler.FLASCompiler;
import org.flasck.flas.compiler.jsgen.packaging.JSUploader;
import org.flasck.flas.errors.ErrorResult;
import org.flasck.flas.errors.ErrorResultException;
import org.flasck.flas.repository.AssemblyVisitor;
import org.flasck.flas.repository.Repository;
import org.flasck.jvm.ziniki.ContentObject;
import org.flasck.jvm.ziniki.FileContentObject;
import org.flasck.jvm.ziniki.PackageSources;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.bridge.SLF4JBridgeHandler;
import org.slf4j.impl.StaticLoggerBinder;
import org.zinutils.hfs.FileHFSFolder;
import org.zinutils.streamedlogger.api.Level;

public class Main {
	public static void main(String[] args) {
		setLogLevels();
		if (args != null && args.length >= 1 && "--lsp".equals(args[0])) {
			StaticLoggerBinder.setLevel("Compiler", Level.INFO);
			LSPMain.run(args);
			return; // there should be background threads keeping this alive ...
		}
		boolean failed;
		try {
			failed = standardCompiler(null, args);
		} catch (ErrorResultException ex) {
			try {
				((ErrorResult) ex.errors).showTo(new PrintWriter(System.out), 0);
			} catch (IOException ee) {
				// can't really do much here
			}
			failed = true;
		} catch (Throwable e) {
			Logger logger = LoggerFactory.getLogger("Compiler");
			logger.error("exception thrown", e);
			failed = true;
		}
		System.exit(failed?1:0);
	}

	public static boolean standardCompiler(File saveParsingTokens, String... args) throws IOException, ErrorResultException {
		ErrorResult errors = new ErrorResult(saveParsingTokens);
		Configuration config = new Configuration(errors, args);
		if (!config.preCompilation())
			return false;
		
		FLASCompiler ret = commonCompiler(errors, config);
		errors.closeTokenStream();
		// This is to do with Android
//		if (compiler.getBuilder() != null)
//			compiler.getBuilder().build();
		
		return errors.hasErrors() || ret == null;
	}
	
	// If we are the embedded Ziniki compiler, store the resulting package in S3
	public static boolean uploader(ErrorResult errors, Configuration config, PackageSources cpv, AssemblyVisitor storer) throws IOException {
		Repository repository = new Repository();
		FLASCompiler compiler = new FLASCompiler(config, errors, repository, null);
		compiler.uploader((JSUploader) storer);
		compiler.loadFLIMFromContentStore();
		compiler.parse(cpv);
		if (errors.hasErrors())
			return true;
		for (ContentObject web : cpv.webs())
			compiler.splitWeb(web);
		if (errors.hasErrors())
			return true;

		compiler.stage2(Arrays.asList(cpv));
		if (errors.hasErrors())
			return true;

		compiler.storeAssemblies(storer);
		
		return errors.hasErrors();
	}

	private static FLASCompiler commonCompiler(ErrorResult errors, Configuration config) throws IOException, FileNotFoundException, ErrorResultException {
		FLASCompiler compiler = doCompilation(errors, config);
		if (errors.hasErrors()) {
			Writer osw;
			File f = config.writeErrorsTo();
			if (f != null)
				osw = new FileWriter(f);
			else
				osw = new OutputStreamWriter(System.out, StandardCharsets.UTF_8);
			errors.showTo(new PrintWriter(osw, true), 0);
			return null;
		}
		return compiler;
	}

	private static FLASCompiler doCompilation(ErrorResult errors, Configuration config) throws IOException, FileNotFoundException, ErrorResultException {
		if (errors.hasErrors()) {
			return null;
		}

		Repository repository = new Repository();
		FLASCompiler compiler = new FLASCompiler(config, errors, repository, null);
		if (compiler.loadFLIMFromFiles())
			return null;
		if (config.inputs.isEmpty()) {
			errors.message((InputPosition)null, "there are no input packages");
			return null;
		}
		for (File web : config.webs) {
			if (!web.canRead()) {
				errors.message((InputPosition) null, "there is no web input: " + web);
				continue;
			}
			if (web.isDirectory()) {
				compiler.splitWeb(new FileHFSFolder(web));
			} else { // assume it is a zip
				compiler.splitWeb(new FileContentObject(web));
			}
		}
		if (errors.hasErrors())
			return null;

		List<PackageSources> packages = new ArrayList<>();
		for (File input : config.inputs)
			packages.add(compiler.processInputFromDirectory(input));

		if (compiler.stage2(packages))
			return null;
		else
			return compiler;
	}

	public static void setLogLevels() {
		Level level = Level.WARN;
		String arg = System.getProperty("org.flas.compiler.tracing");
		if (arg != null) {
			level = Level.valueOf(arg.toUpperCase());
		}
		String defarg = System.getProperty("streamlogger.defaultLevel");
		if (defarg == null) {
			System.setProperty("streamlogger.defaultLevel", "WARN");
		}
		SLF4JBridgeHandler.removeHandlersForRootLogger();
		SLF4JBridgeHandler.install();
		StaticLoggerBinder.defaultLevel("Compiler", level);
		StaticLoggerBinder.defaultLevel("Traverser", level);
		StaticLoggerBinder.defaultLevel("Resolver", level);
		StaticLoggerBinder.defaultLevel("Lifter", level);
		StaticLoggerBinder.defaultLevel("Patterns", level);
		StaticLoggerBinder.defaultLevel("TOPatterns", level);
		StaticLoggerBinder.defaultLevel("TypeChecker", level);
		StaticLoggerBinder.defaultLevel("TCUnification", level);
		StaticLoggerBinder.defaultLevel("HSI", level);
		StaticLoggerBinder.defaultLevel("Generator", level);
		StaticLoggerBinder.defaultLevel("IdemHandler", level);
		StaticLoggerBinder.defaultLevel("assembler", level);
		StaticLoggerBinder.defaultLevel("awstxstore", level);
		StaticLoggerBinder.defaultLevel("org.ziniki.awstxstore", level);
		StaticLoggerBinder.defaultLevel("GrammarChecker", level);

		StaticLoggerBinder.defaultLevel("TestStages", Level.INFO);
		StaticLoggerBinder.defaultLevel("CallTracker", level);
		StaticLoggerBinder.defaultLevel("tdaserver", level);
		StaticLoggerBinder.defaultLevel("org.glassfish.grizzly", level);
		StaticLoggerBinder.defaultLevel("org.glassfish.grizzly.nio.GracefulShutdownRunner", Level.ERROR);
		StaticLoggerBinder.defaultLevel("DI", level);
		StaticLoggerBinder.defaultLevel("ziwshtext", level);

		StaticLoggerBinder.defaultLevel("TestRunner", level);
		StaticLoggerBinder.defaultLevel("ZiWSH", level);
		StaticLoggerBinder.defaultLevel("FlasckLib", level);
		StaticLoggerBinder.defaultLevel("ZiwshClient", level);
		StaticLoggerBinder.defaultLevel("Ziniki", level);
		StaticLoggerBinder.defaultLevel("ZinikiZiwsh", level);
		StaticLoggerBinder.defaultLevel("ZinikiTI", level);
		StaticLoggerBinder.defaultLevel("UOWExec", level);
		StaticLoggerBinder.defaultLevel("IMUnitOfWork", level);
		StaticLoggerBinder.defaultLevel("Broker", level);
		StaticLoggerBinder.defaultLevel("Utils", level);
		StaticLoggerBinder.defaultLevel("BrokerDelegate", level);
		StaticLoggerBinder.defaultLevel("BTResponder", level);
		StaticLoggerBinder.defaultLevel("ClientContext", level);
		StaticLoggerBinder.defaultLevel("ZinDelivery", level);
		StaticLoggerBinder.defaultLevel("Dispatcher", level);
		StaticLoggerBinder.defaultLevel("Send", level);
		StaticLoggerBinder.defaultLevel("GLS", level);
		StaticLoggerBinder.defaultLevel("TxManagerThreading", level);
		StaticLoggerBinder.defaultLevel("Security", level);
		StaticLoggerBinder.defaultLevel("Uploader", level);
		StaticLoggerBinder.defaultLevel("ZinikiRelDB", level);
		
		StaticLoggerBinder.defaultLevel("ErrorResult", level);

		StaticLoggerBinder.defaultLevel("DebugLog", Level.INFO);

		// Turn on HTTP tracing
//		StaticLoggerBinder.defaultLevel("org.apache.http", Level.DEBUG);
		// but turn off wire format
//		StaticLoggerBinder.defaultLevel("org.apache.http.wire", Level.WARN);
	}
}
