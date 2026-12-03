FROM alpine:3.15.3

ARG nativeImageLocation=target/graalvm-native-image/codacy-coverage-reporter

RUN apk add --no-cache git && git config --system --add safe.directory '*'

COPY ${nativeImageLocation} /app/codacy-coverage-reporter

WORKDIR /code

ENTRYPOINT [ "/app/codacy-coverage-reporter" ]
