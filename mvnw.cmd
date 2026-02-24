@ECHO OFF
SETLOCAL

REM Lightweight Maven wrapper for Windows.
REM Delegates to the locally installed `mvn` binary.

WHERE mvn >NUL 2>&1
IF %ERRORLEVEL% EQU 0 (
  mvn %*
) ELSE (
  ECHO Apache Maven is required to run this project. Please install Maven and ensure it is on your PATH.
  EXIT /B 1
)

ENDLOCAL

