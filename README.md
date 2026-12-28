# Gitea Checks API Plugin <!-- omit in toc -->

[![Build Status](https://ci.jenkins.io/buildStatus/icon?job=Plugins%2Fgitea-checks-plugin%2Fmain)](https://ci.jenkins.io/job/Plugins/job/gitea-checks-plugin/job/main)
[![Coverage](https://ci.jenkins.io/buildStatus/icon?job=Plugins%2Fgitea-checks-plugin%2Fmain&subject=coverage&status=%24%7BinstructionCoverage%7D&color=%24%7BcolorInstructionCoverage%7D)](https://ci.jenkins.io/job/Plugins/job/gitea-checks-plugin/job/main/coverage)
[![Version](https://img.shields.io/jenkins/plugin/v/gitea-checks.svg)](https://plugins.jenkins.io/gitea-checks)
[![Changelog](https://img.shields.io/github/release/jenkinsci/gitea-checks-plugin.svg?label=changelog)](https://github.com/jenkinsci/gitea-checks-plugin/releases/latest)
[![Installs](https://img.shields.io/jenkins/plugin/i/gitea-checks.svg?color=blue)](https://plugins.jenkins.io/gitea-checks)

![Gitea Checks Plugin Cover](docs/images/gitea-checks-plugin-cover.png)

This plugin publishes checks to Gitea through Gitea API, while it implements the extension points defined in 
[Checks API Plugin](https://github.com/jenkinsci/checks-api-plugin). It is an adapted version of the 
[github-checks-plugin](https://github.com/jenkinsci/github-checks-plugin), which uses the Gitea API client
from [gitea-plugin](https://github.com/jenkinsci/gitea-plugin).

- [Features](#features)
  - [Using the plugin with Jenkins](#using-the-plugin-with-jenkins)
    - [1. Configure the Gitea server](#1-configure-the-gitea-server)
    - [2. Set up a job](#2-set-up-a-job)
    - [3. Publish checks from a Pipeline](#3-publish-checks-from-a-pipeline)
  - [Build Status Check](#build-status-check)
- [Contributing](#contributing)
- [Acknowledgements](#acknowledgements)
- [LICENSE](#license)
 
## Features

*Prerequisite: Jenkins needs a Gitea server configured in Jenkins settings, and jobs need Gitea API credentials.*

### Using the plugin with Jenkins

This plugin lets Jenkins publish checks from the Checks API as Gitea commit statuses. Install the Gitea and Gitea Checks plugins.

#### 1. Configure the Gitea server

Open **Manage Jenkins** → **System**, find **Gitea Servers**, and add your server's name and URL. To let Jenkins manage webhooks, enable **Manage hooks** and select a token credential.

#### 2. Set up a job

Create an **Organization Folder** or **Multibranch Pipeline** with a Gitea source. Select your server, the repository owner, and a Gitea personal access token credential. This credential is used to publish checks, so it needs permission to write commit statuses.

Jobs using plain Git are also supported if the remote is `https://server/owner/repository.git` (default port) and its credential is accepted by the Gitea plugin.

#### 3. Publish checks from a Pipeline

In a Multibranch Pipeline, add the `publishChecks` steps to the `Jenkinsfile` in your repository; no extra job setting is needed for this plugin.

```groovy
pipeline {
    agent any

    stages {
        stage('Build') {
            steps {
                publishChecks name: 'Build Check', status: 'IN_PROGRESS', summary: 'Build is in progress.'
                echo 'Building the project...'
            }
        }
    }
    post {
        success {
            publishChecks name: 'Build Check', status: 'COMPLETED', conclusion: 'SUCCESS', summary: 'Build succeeded.'
        }
        unsuccessful {
            publishChecks name: 'Build Check', status: 'COMPLETED', conclusion: 'FAILURE', summary: 'Build did not succeed.'
        }
    }
}
```

The check `name` becomes the status context, `summary` becomes the description (up to 256 characters), and `detailsURL`, if set, becomes the target link.

### Build Status Check

![Gitea Commit Status](docs/images/gitea-status-checks.png)

This plugin implements [the status checks feature from Checks API Plugin](https://github.com/jenkinsci/checks-api-plugin#build-status-check) 
to publish statuses (pending, in progress, and completed) to Gitea.

Gitea commit status are rather simple compared to GitHub checks: Gitea commit status show the *state*, a *check context*
used as a identifier for a specific check and a *check description*. The *check context* can be used in Gitea to specify
required checks for a specific branch (See `Gitea Branch Protection`).

![Gitea Branch Protection](docs/images/gitea-branch-protection.png)

## Contributing

Refer to our [contribution guidelines](https://github.com/jenkinsci/.github/blob/master/CONTRIBUTING.md)

## Acknowledgements

Thanks to the developers of the [gitea-plugin](https://github.com/jenkinsci/gitea-plugin) to provide the *Gitea*
integration into Jenkins. Publishing checks to *GIT* providers in this way wouldn't be possible without the Jenkins
ecosystem: The [Checks API Plugin](https://github.com/jenkinsci/checks-api-plugin) provides the necessary base and
the [github-checks-plugin](https://github.com/jenkinsci/github-checks-plugin) provides a reference implementation.
With these prerequisites it was straight forward to copy the [github-checks-plugin](https://github.com/jenkinsci/github-checks-plugin)
implementation and adapt it to the more simpler *Gitea*.

This plugin was started as a [Google Summer of Code 2020 project](https://summerofcode.withgoogle.com/projects/#5139745388101632), special thanks to the support from [Jenkins GSoC SIG](https://www.jenkins.io/sigs/gsoc/) and the entire community.

## LICENSE

Licensed under MIT, see [LICENSE](LICENSE)
