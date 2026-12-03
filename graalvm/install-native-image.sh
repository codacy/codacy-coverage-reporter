#!/usr/bin/env bash

# gu's component catalog is gone (404), so sbt-native-image can't install native-image itself.
set -euo pipefail

graal_home=$(sbt -batch -no-colors -error "print nativeImageGraalHome" | tail -n 1)
if [ -x "$graal_home/bin/native-image" ]; then exit 0; fi

release() { sed -n "s/^$1=\"\{0,1\}\([^\"]*\)\"\{0,1\}$/\1/p" "$graal_home/release"; }
graal_version=$(release GRAALVM_VERSION)
java_major=$(release JAVA_VERSION | cut -d. -f1)
os=$(release OS_NAME | tr '[:upper:]' '[:lower:]')
case "$(release OS_ARCH)" in
  x86_64 | amd64) arch=amd64 ;;
  aarch64 | arm64) arch=aarch64 ;;
  *) echo "unsupported arch $(release OS_ARCH)" >&2; exit 1 ;;
esac

jar="native-image-installable-svm-java${java_major}-${os}-${arch}-${graal_version}.jar"
curl -fsSL -o "/tmp/$jar" "https://github.com/graalvm/graalvm-ce-builds/releases/download/vm-${graal_version}/$jar"
"$graal_home/bin/gu" install -L "/tmp/$jar"
