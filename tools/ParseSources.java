import javax.tools.*;
import com.sun.source.util.JavacTask;
import java.nio.file.*;
import java.util.*;
/** Syntax-only fallback. Explicitly NOT a NeoForge compilation. */
class ParseSources {
    public static void main(String[] args)throws Exception{
        var compiler=ToolProvider.getSystemJavaCompiler();
        try(var files=compiler.getStandardFileManager(null,null,null)){
            var d=new DiagnosticCollector<JavaFileObject>();
            var input=files.getJavaFileObjectsFromStrings(Arrays.asList(args));
            var task=(JavacTask)compiler.getTask(null,files,d,List.of("-proc:none"),null,input);
            int n=0;for(var c:task.parse())n++;
            for(var x:d.getDiagnostics())System.out.println(x);
            if(d.getDiagnostics().stream().anyMatch(x->x.getKind()==Diagnostic.Kind.ERROR))throw new IllegalStateException("syntax error");
            System.out.println("PILOT_JAVA_PARSE_ONLY_OK files="+n);
        }
    }
}
