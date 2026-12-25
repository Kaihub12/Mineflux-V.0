import com.sun.source.util.JavacTask;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;
public class SyntaxCheck {
 public static void main(String[] args)throws Exception{
   var compiler=ToolProvider.getSystemJavaCompiler();
   if(compiler==null)throw new IllegalStateException("JDK compiler absent");
   var diags=new DiagnosticCollector<JavaFileObject>();
   try(var fm=compiler.getStandardFileManager(diags,null,null)){
      JavacTask t=(JavacTask)compiler.getTask(null,fm,diags,List.of("-proc:none","-source","21"),null,
        fm.getJavaFileObjectsFromStrings(Arrays.asList(args)));
      int units=0;for(var tree:t.parse())units++;
      for(var d:diags.getDiagnostics())System.err.println(d);
      if(diags.getDiagnostics().stream().anyMatch(d->d.getKind()==Diagnostic.Kind.ERROR))throw new IllegalStateException("parse error");
      System.out.println("PARSE PASS "+units+" Java units; syntax only, not NeoForge typecheck");
   }
 }
}
