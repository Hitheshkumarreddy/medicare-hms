#!/usr/bin/env sh
# Clears broken / half-finished Maven downloads so they are downloaded again.
R="$HOME/.m2/repository"
find "$R" -name "*.lastUpdated" -delete 2>/dev/null
find "$R" -name "*.part" -delete 2>/dev/null
rm -rf "$R/org/springframework/spring-aop" "$R/org/springframework/boot/spring-boot-starter-jdbc" \
       "$R/org/junit/platform/junit-platform-commons"
echo "Done. Now reload the Maven project in your IDE."
