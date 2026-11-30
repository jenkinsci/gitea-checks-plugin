package io.jenkins.plugins.checks.gitea;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.cloudbees.plugins.credentials.common.StandardCredentials;
import edu.hm.hafner.util.FilteredLog;
import hudson.EnvVars;
import hudson.model.Job;
import hudson.model.Run;
import hudson.model.TaskListener;
import hudson.plugins.git.GitSCM;
import hudson.plugins.git.Revision;
import hudson.plugins.git.UserRemoteConfig;
import hudson.plugins.git.util.BuildData;
import java.io.IOException;
import java.util.Optional;
import org.eclipse.jgit.lib.ObjectId;
import org.junit.jupiter.api.Test;

class GitSCMChecksContextTest {
    private static final String SHA = "0123456789abcdef0123456789abcdef01234567";

    @Test
    void shouldGetRepository() {
        for (String url : new String[] {
            "git@197.168.2.0:jenkinsci/gitea-checks-plugin",
            "git@localhost:jenkinsci/gitea-checks-plugin",
            "git@github.com:jenkinsci/gitea-checks-plugin",
            "http://github.com/jenkinsci/gitea-checks-plugin.git",
            "https://github.com/jenkinsci/gitea-checks-plugin.git"
        }) {
            assertThat(new GitSCMChecksContext(mock(Run.class), "").getRepository(url))
                    .isEqualTo("jenkinsci/gitea-checks-plugin");
        }
    }

    @Test
    void shouldGetRepositoryWithoutGitSuffix() {
        assertThat(new GitSCMChecksContext(mock(Run.class), "")
                        .getRepository("https://github.com/jenkinsci/gitea-checks-plugin"))
                .isEqualTo("jenkinsci/gitea-checks-plugin");
    }

    @Test
    void shouldReturnEmptyRepositoryForNullOrBlankUrl() {
        var context = new GitSCMChecksContext(mock(Run.class), "");

        assertThat(context.getRepository((String) null)).isEmpty();
        assertThat(context.getRepository("")).isEmpty();
        assertThat(context.getRepository("  ")).isEmpty();
    }

    @Test
    void shouldReturnEmptyRepositoryForUnsupportedUrls() {
        var context = new GitSCMChecksContext(mock(Run.class), "");

        assertThat(context.getRepository("http://")).isEmpty();
        assertThat(context.getRepository("httpfoo")).isEmpty();
        assertThat(context.getRepository("https://github.com/jenkinsci")).isEmpty();
        assertThat(context.getRepository("https://github.com/a/b/c")).isEmpty();
        assertThat(context.getRepository("ssh://github.com/jenkinsci/gitea-checks-plugin"))
                .isEmpty();
    }

    @Test
    void shouldGetRepositoryFromUserRemoteConfig() {
        var context = createContext("git@localhost:jenkinsci/gitea-checks-plugin.git", null);

        assertThat(context.getRepository()).isEqualTo("jenkinsci/gitea-checks-plugin");
        assertThat(context.getRepoOwner()).isEqualTo("jenkinsci");
        assertThat(context.getRepo()).isEqualTo("gitea-checks-plugin");
    }

    @Test
    void shouldReturnEmptyRepositoryWhenUserRemoteConfigHasNoUrl() {
        assertThat(createContext(null, null).getRepository()).isEmpty();
    }

    @Test
    void shouldGetGiteaServerUrl() {
        assertThat(createContext("http://gitea.example.com/jenkinsci/gitea-checks-plugin", null)
                        .getGiteaServerUrl())
                .isEqualTo("https://gitea.example.com");
    }

    @Test
    void shouldReturnEmptyServerUrlWhenUrlIsMalformed() {
        assertThat(createContext("git@localhost:jenkinsci/gitea-checks-plugin", null)
                        .getGiteaServerUrl())
                .isEmpty();
    }

    @Test
    void shouldThrowIllegalStateExceptionWhenGetServerUrlButNoUrlAvailable() {
        var context = createContext(null, null);

        assertThatThrownBy(context::getGiteaServerUrl)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Repository URL is null");
    }

    @Test
    void shouldGetHeadShaFromEnvironment() throws Exception {
        var run = mockRun(SHA);

        assertThat(new GitSCMChecksContext(run, "").getHeadSha()).isEqualTo(SHA);
    }

    @Test
    void shouldGetHeadShaFromBuildData() throws Exception {
        var run = mockRun("");
        var buildData = mock(BuildData.class);
        when(buildData.getLastBuiltRevision()).thenReturn(new Revision(ObjectId.fromString(SHA)));
        when(run.getAction(BuildData.class)).thenReturn(buildData);

        assertThat(new GitSCMChecksContext(run, "").getHeadSha()).isEqualTo(SHA);
    }

    @Test
    void shouldReturnEmptyHeadShaWhenNoRevisionAvailable() throws Exception {
        var run = mockRun(null);
        assertThat(new GitSCMChecksContext(run, "").getHeadSha()).isEmpty();

        var buildData = mock(BuildData.class);
        when(run.getAction(BuildData.class)).thenReturn(buildData);
        assertThat(new GitSCMChecksContext(run, "").getHeadSha()).isEmpty();
    }

    @Test
    void shouldReturnEmptyHeadShaWhenEnvironmentFails() throws Exception {
        var run = mock(Run.class);
        when(run.getEnvironment(any(TaskListener.class))).thenThrow(new IOException("failure"));
        assertThat(new GitSCMChecksContext(run, "").getHeadSha()).isEmpty();

        var interrupted = mock(Run.class);
        when(interrupted.getEnvironment(any(TaskListener.class))).thenThrow(new InterruptedException("failure"));
        assertThat(new GitSCMChecksContext(interrupted, "").getHeadSha()).isEmpty();
    }

    @Test
    void shouldReturnFalseWhenValidateContextButRepositoryIsEmpty() {
        var logger = new FilteredLog("");
        var context = createContext("unsupported", "credentials");

        assertThat(context.isValid(logger)).isFalse();
        assertThat(logger.getErrorMessages()).anyMatch(m -> m.startsWith("Repository url is not valid"));
    }

    private GitSCMChecksContext createContext(final String url, final String credentialsId) {
        var job = mock(Job.class);
        var run = mock(Run.class);
        when(run.getParent()).thenReturn(job);

        var scm = mock(GitSCM.class);
        var config = mock(UserRemoteConfig.class);
        when(config.getUrl()).thenReturn(url);
        when(config.getCredentialsId()).thenReturn(credentialsId);

        var facade = mock(SCMFacade.class);
        when(facade.findGitSCM(run)).thenReturn(Optional.of(scm));
        when(facade.getUserRemoteConfig(scm)).thenReturn(config);
        when(facade.findGiteaAppCredentials(job, "credentials"))
                .thenReturn(Optional.of(mock(StandardCredentials.class)));

        return new GitSCMChecksContext(run, "", facade);
    }

    private Run<?, ?> mockRun(final String gitCommit) throws Exception {
        var run = mock(Run.class);
        var env = new EnvVars();
        if (gitCommit != null) {
            env.put("GIT_COMMIT", gitCommit);
        }
        when(run.getEnvironment(any(TaskListener.class))).thenReturn(env);
        return run;
    }
}
