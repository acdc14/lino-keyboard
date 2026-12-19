# Toolchain for Lino Keyboard. Every download is pinned and verified with SHA-256.
# Target `app`: JDK, Android SDK (build pieces), ktlint, gitleaks. Target `emulator`: adds the emulator and the
# reference system image (AOSP `default`: no Google services needed, and it fits the CI runner's disk).
# Target `emulator29`: adds the minSdk system image, for the release E2E only (tools/e2e.sh --benchmark).
FROM eclipse-temurin:21-jdk-noble@sha256:43151467884a80872f6b3683c08969a8d07188ce3d0c357da52bb7e931c350c1 AS app

ARG GITLEAKS_VERSION=8.30.1
ARG GITLEAKS_SHA256=551f6fc83ea457d62a0d98237cbad105af8d557003051f41f3e7ca7b3f2470eb
ARG KTLINT_VERSION=1.8.0
ARG KTLINT_SHA256=a3fd620207d5c40da6ca789b95e7f823c54e854b7fade7f613e91096a3706d75
ARG BUILD_TOOLS_ZIP=build-tools_r36.1_linux.zip
ARG BUILD_TOOLS_SHA256=a7b5889e4a79fcf3b0976bef40d401f4240fb1eed891d9d91169da1111e11d78
ARG PLATFORM_ZIP=platform-36_r02.zip
ARG PLATFORM_SHA256=37607369a28c5b640b3a7998868d45898ebcb777565a0e85f9acf36f29631d2e
ARG PLATFORM_TOOLS_ZIP=platform-tools_r37.0.3-linux.zip
ARG PLATFORM_TOOLS_SHA256=214548146cadb2ca3508143d8a1d4be4c59de5bb837253e3ede89ed74cf450d1

ENV ANDROID_HOME=/opt/android-sdk \
    GRADLE_USER_HOME=/cache/gradle \
    HOME=/cache/home
ENV PATH=$PATH:$ANDROID_HOME/platform-tools

# Fetches a URL into /tmp/dl and checks its SHA-256.
COPY tools/docker/fetch.sh /usr/local/bin/fetch
RUN apt-get update \
 && apt-get install -y --no-install-recommends ca-certificates curl git unzip util-linux \
 && rm -rf /var/lib/apt/lists/* \
 && fetch "https://github.com/gitleaks/gitleaks/releases/download/v${GITLEAKS_VERSION}/gitleaks_${GITLEAKS_VERSION}_linux_x64.tar.gz" "$GITLEAKS_SHA256" \
 && tar -xzf /tmp/dl -C /usr/local/bin gitleaks \
 && fetch "https://github.com/pinterest/ktlint/releases/download/${KTLINT_VERSION}/ktlint" "$KTLINT_SHA256" \
 && install -m 0755 /tmp/dl /usr/local/bin/ktlint \
 && R=https://dl.google.com/android/repository \
 && mkdir -p "$ANDROID_HOME/build-tools" "$ANDROID_HOME/platforms" \
 && fetch "$R/$BUILD_TOOLS_ZIP" "$BUILD_TOOLS_SHA256" && unzip -q /tmp/dl -d /tmp/x && mv /tmp/x/* "$ANDROID_HOME/build-tools/36.1.0" \
 && fetch "$R/$PLATFORM_ZIP" "$PLATFORM_SHA256" && unzip -q /tmp/dl -d "$ANDROID_HOME/platforms" \
 && fetch "$R/$PLATFORM_TOOLS_ZIP" "$PLATFORM_TOOLS_SHA256" && unzip -q /tmp/dl -d "$ANDROID_HOME" \
 && rm -rf /tmp/dl /tmp/x \
 && git config --system safe.directory /app

COPY tools/docker/entrypoint.sh /usr/local/bin/entrypoint
WORKDIR /app
ENTRYPOINT ["entrypoint"]

FROM app AS emulator
ARG EMULATOR_ZIP=emulator-linux_x64-16970787.zip
ARG EMULATOR_SHA256=a4405349d8a9c52136ab7861e5331dc40e85574bd91cb8889a298a2ff4c52e26
ARG SYSTEM_IMAGE_ZIP=x86_64-36_r02.zip
ARG SYSTEM_IMAGE_SHA256=e1b9d9fb665001ef27b16e57d8762a2d54aec6bff617e17506edb8676667b9da
RUN apt-get update \
 && apt-get install -y --no-install-recommends libpulse0 libnss3 libxcomposite1 libxcursor1 libxdamage1 libxi6 libxtst6 libgl1 libasound2t64 libdbus-1-3 \
 && rm -rf /var/lib/apt/lists/* \
 && R=https://dl.google.com/android/repository \
 && fetch "$R/$EMULATOR_ZIP" "$EMULATOR_SHA256" && unzip -q /tmp/dl -d "$ANDROID_HOME" \
 && mkdir -p "$ANDROID_HOME/system-images/android-36/default" \
 && fetch "$R/sys-img/android/$SYSTEM_IMAGE_ZIP" "$SYSTEM_IMAGE_SHA256" && unzip -q /tmp/dl -d "$ANDROID_HOME/system-images/android-36/default" \
 && rm -f /tmp/dl
ENV PATH=$PATH:$ANDROID_HOME/emulator

FROM emulator AS emulator29
ARG SYSTEM_IMAGE_29_ZIP=x86_64-29_r08-linux.zip
ARG SYSTEM_IMAGE_29_SHA256=b5c3fda1f4b4931c30518d342e4ad5f7464945e0cdced3538d4ff2e12f7bf201
RUN mkdir -p "$ANDROID_HOME/system-images/android-29/default" \
 && fetch "https://dl.google.com/android/repository/sys-img/android/$SYSTEM_IMAGE_29_ZIP" "$SYSTEM_IMAGE_29_SHA256" \
 && unzip -q /tmp/dl -d "$ANDROID_HOME/system-images/android-29/default" \
 && chmod -R a+rX "$ANDROID_HOME/system-images/android-29" \
 && rm -f /tmp/dl
