import javax.tools.ToolProvider;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import com.sun.source.util.JavacTask;
import java.nio.file.Path;
import java.util.Arrays;
/** Java grammar check only; intentionally does not claim a NeoForge typecheck. */
class ParseOnly{
    public static void main(String[] args)throws Exception{
        var compiler=ToolProvider.getSystemJavaCompiler();
        var diagnostics=new DiagnosticCollector<JavaFileObject>();
        try(var fm=compiler.getStandardFileManager(diagnostics,null,null)){
            var task=(JavacTask)compiler.getTask(null,fm,diagnostics,java.util.List.of("-proc:none"),null,
                    fm.getJavaFileObjectsFromPaths(Arrays.stream(args).map(Path::of).toList()));
            int n=0;for(var ignored:task.parse())n++;
            for(var d:diagnostics.getDiagnostics())if(d.getKind()==Diagnostic.Kind.ERROR)throw new IllegalStateException(d.toString());
            System.out.println("Java 21 syntax parsed: "+n+" files. Minecraft symbols/types NOT checked.");
        }
    }
}
