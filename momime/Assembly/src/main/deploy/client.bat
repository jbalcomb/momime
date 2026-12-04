title MoM IME Client ${project.version}

set javapath=
if exist jre\bin\java.exe set javapath=jre\bin\

for /F %%a in (lib\classpaths\client-classpath-windows.txt) do set libcp=%%a
%javapath%java -version
rem The client picks a UI scale to suit the screen; set MOMIME_UI_SCALE to choose one yourself, e.g. 1, 1.5 or 2
set uiscale=
if not "%MOMIME_UI_SCALE%"=="" set uiscale=-Dsun.java2d.uiScale=%MOMIME_UI_SCALE%
%javapath%java -Xmx2048m %uiscale% -classpath lib\momime-client-${project.version}.jar;%libcp%;client\mods\* momime.client.MomClientKickOff client