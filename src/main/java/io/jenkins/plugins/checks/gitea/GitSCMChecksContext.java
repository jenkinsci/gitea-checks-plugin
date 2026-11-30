package io.jenkins.plugins.checks.gitea;

import edu.hm.hafner.util.FilteredLog;
import edu.hm.hafner.util.VisibleForTesting;
import edu.umd.cs.findbugs.annotations.CheckForNull;
import hudson.model.Run;
import hudson.model.TaskListener;
import hudson.plugins.git.GitSCM;
import hudson.plugins.git.Revision;
import hudson.plugins.git.UserRemoteConfig;
import hudson.plugins.git.util.BuildData;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Objects;
import java.util.Optional;

/**
 * Provides a {@link GiteaChecksContext} for a Jenkins job that uses a supported
 * {@link GitSCM}.
 */
class GitSCMChecksContext extends GiteaChecksContext {
    private final Run<?, ?> run;

    /**
     * Creates a {@link GitSCMChecksContext} according to the run. All attributes
     * are computed during this period.
     *
     * @param run    a run of a Gitea Branch Source project
     * @param runURL the URL to the Jenkins run
     */
    GitSCMChecksContext(final Run<?, ?> run, final String runURL) {
        this(run, runURL, new SCMFacade());
    }

    GitSCMChecksContext(final Run<?, ?> run, final String runURL, final SCMFacade scmFacade) {
        super(run.getParent(), runURL, scmFacade);

        this.run = run;
    }

    @Override
    protected Optional<Run<?, ?>> getRun() {
        return Optional.of(run);
    }

    @Override
    public String getHeadSha() {
        try {
            String head = getGitCommitEnvironment();
            if (!head.isBlank()) {
                return head;
            }
            return getLastBuiltRevisionFromBuildData();
        } catch (IOException | InterruptedException e) {
            // ignore and return a default
        }
        return "";
    }

    public String getGitCommitEnvironment() throws IOException, InterruptedException {
        return Objects.requireNonNullElse(run.getEnvironment(TaskListener.NULL).get("GIT_COMMIT"), "");
    }

    private String getLastBuiltRevisionFromBuildData() {
        BuildData gitBuildData = run.getAction(BuildData.class);
        if (gitBuildData != null) {
            Revision lastBuiltRevision = gitBuildData.getLastBuiltRevision();
            if (lastBuiltRevision != null) {
                return lastBuiltRevision.getSha1().getName();
            }
        }
        return "";
    }

    @Override
    public String getRepository() {
        String repositoryURL = getUserRemoteConfig().getUrl();
        if (repositoryURL == null) {
            return "";
        }

        return getRepository(repositoryURL);
    }

    @Override
    public String getRepoOwner() {
        return getRepository().split("/")[0];
    }

    @Override
    public String getRepo() {
        return getRepository().split("/")[1];
    }

    @Override
    public String getGiteaServerUrl() {
        String repoUrl = getUserRemoteConfig().getUrl();
        if (repoUrl == null) {
            throw new IllegalStateException(
                    "Repository URL is null for " + getUserRemoteConfig().getName());
        }

        URL url;
        try {
            url = new URL(repoUrl);
        } catch (MalformedURLException e) {
            return "";
        }

        return "https://" + url.getHost();
    }

    @VisibleForTesting
    String getRepository(final String repositoryUrl) {
        if (repositoryUrl == null || repositoryUrl.isBlank()) {
            return "";
        }

        if (repositoryUrl.startsWith("http")) {
            URL url;
            try {
                url = new URL(repositoryUrl);
            } catch (MalformedURLException e) {
                return "";
            }

            String path = url.getPath();
            String[] pathParts = (path.startsWith("/") ? path.substring(1) : path).split("/");
            if (pathParts.length == 2) {
                return pathParts[0] + "/" + removeGitSuffix(pathParts[1]);
            }
        } else if (repositoryUrl.matches("git@.+:.+\\/.+")) {
            return removeGitSuffix(repositoryUrl.split(":")[1]);
        }

        return "";
    }

    private static String removeGitSuffix(final String value) {
        return value.endsWith(".git") ? value.substring(0, value.length() - ".git".length()) : value;
    }

    @Override
    @CheckForNull
    protected String getCredentialsId() {
        return getUserRemoteConfig().getCredentialsId();
    }

    private UserRemoteConfig getUserRemoteConfig() {
        return getScmFacade().getUserRemoteConfig(resolveGitSCM());
    }

    private GitSCM resolveGitSCM() {
        Optional<GitSCM> gitSCM = getScmFacade().findGitSCM(run);
        if (gitSCM.isPresent()) {
            return gitSCM.get();
        }
        throw new IllegalStateException(
                "Skipped publishing Gitea checks: no Git SCM source available for job: " + getJob().getName());
    }

    @Override
    public boolean isValid(final FilteredLog logger) {
        logger.logError("   Trying to resolve checks parameters from Git SCM...");

        if (!getScmFacade().findGitSCM(run).isPresent()) {
            logger.logError("Job does not use Git SCM");

            return false;
        }

        if (!hasValidCredentials(logger)) {
            logger.logError("Job does not have valid credentials");

            return false;
        }

        String repository = getRepository();
        if (repository.isEmpty()) {
            logger.logError("Repository url is not valid, requiring one of the following schemes:\n"
                    + "\t1. \"git@git-server:repository-owner/repository(.git)\"\n"
                    + "\t2. \"http(s)://git-server/repository-owner/repository(.git)\"");

            return false;
        }

        if (getHeadSha().isEmpty()) {
            logger.logError("No HEAD SHA found for '%s'", repository);

            return false;
        }

        logger.logInfo("Using GitSCM repository '%s' for Gitea checks", repository);

        return true;
    }
}
