import org.apache.maven.repository.internal.MavenRepositorySystemUtils;
import org.eclipse.aether.*;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.collection.CollectRequest;
import org.eclipse.aether.connector.basic.BasicRepositoryConnectorFactory;
import org.eclipse.aether.graph.*;
import org.eclipse.aether.impl.DefaultServiceLocator;
import org.eclipse.aether.repository.*;
import org.eclipse.aether.spi.connector.RepositoryConnectorFactory;
import org.eclipse.aether.spi.connector.transport.TransporterFactory;
import org.eclipse.aether.transport.file.FileTransporterFactory;
import java.nio.file.*;
import java.util.*;

// 실행: java -cp "$MAVEN_HOME/lib/*" Quiz.java   (Maven에 들어 있는 의존성 해석 엔진 그대로)
@SuppressWarnings("deprecation")
public class Quiz {
    static Path repo;

    static void pom(String a, String v, String... deps) throws Exception {   // a는 deps(“이름:버전”)에 의존
        Path d = repo.resolve("q/" + a + "/" + v);
        Files.createDirectories(d);
        StringBuilder sb = new StringBuilder();
        for (String x : deps) sb.append("<dependency><groupId>q</groupId><artifactId>").append(x.split(":")[0])
                .append("</artifactId><version>").append(x.split(":")[1]).append("</version></dependency>");
        Files.writeString(d.resolve(a + "-" + v + ".pom"), "<project><modelVersion>4.0.0</modelVersion><groupId>q</groupId><artifactId>" + a
                + "</artifactId><version>" + v + "</version><dependencies>" + sb + "</dependencies></project>");
    }

    public static void main(String[] args) throws Exception {
        repo = Files.createTempDirectory("repo");
        pom("z", "1.0"); pom("z", "2.0"); pom("z", "3.0");
        pom("y", "1.0", "z:1.0"); pom("x", "1.0", "y:1.0"); pom("v", "1.0", "z:1.0"); pom("w", "1.0", "z:2.0");
        DefaultServiceLocator loc = MavenRepositorySystemUtils.newServiceLocator();
        loc.addService(RepositoryConnectorFactory.class, BasicRepositoryConnectorFactory.class);
        loc.addService(TransporterFactory.class, FileTransporterFactory.class);
        RepositorySystem sys = loc.getService(RepositorySystem.class);
        DefaultRepositorySystemSession s = MavenRepositorySystemUtils.newSession();
        s.setLocalRepositoryManager(sys.newLocalRepositoryManager(s, new LocalRepository(repo.resolve("local").toFile())));
        s.setChecksumPolicy(RepositoryPolicy.CHECKSUM_POLICY_IGNORE);
        RemoteRepository remote = new RemoteRepository.Builder("q", "default", repo.toUri().toString()).build();
        String[][] cases = { { "x", "w" }, { "v", "w" }, { "v", "w", "managed" } };
        StringBuilder out = new StringBuilder();
        for (String[] c : cases) {
            CollectRequest r = new CollectRequest();
            r.setRepositories(List.of(remote));
            for (String a : c) if (!a.equals("managed")) r.addDependency(new Dependency(new DefaultArtifact("q:" + a + ":1.0"), "compile"));
            if (List.of(c).contains("managed")) r.addManagedDependency(new Dependency(new DefaultArtifact("q:z:3.0"), "compile"));
            Deque<DependencyNode> todo = new ArrayDeque<>(List.of(sys.collectDependencies(s, r).getRoot()));
            while (!todo.isEmpty()) {
                DependencyNode n = todo.pop();
                if (n.getArtifact() != null && n.getArtifact().getArtifactId().equals("z")) out.append(n.getArtifact().getVersion()).append(" ");
                todo.addAll(n.getChildren());
            }
            out.append("| ");
        }
        System.out.println(out.toString().trim());
    }
}
