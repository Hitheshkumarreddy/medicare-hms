@echo off
REM Clears broken / half-finished Maven downloads so they are downloaded again.
echo Cleaning failed Maven downloads in %USERPROFILE%\.m2\repository ...
del /s /q "%USERPROFILE%\.m2\repository\*.lastUpdated" >nul 2>&1
del /s /q "%USERPROFILE%\.m2\repository\*.part" >nul 2>&1
rmdir /s /q "%USERPROFILE%\.m2\repository\org\springframework\spring-aop" >nul 2>&1
rmdir /s /q "%USERPROFILE%\.m2\repository\org\springframework\boot\spring-boot-starter-jdbc" >nul 2>&1
rmdir /s /q "%USERPROFILE%\.m2\repository\org\junit\platform\junit-platform-commons" >nul 2>&1
echo Done. Now in IntelliJ: Maven panel ^> "Reload All Maven Projects".
pause
