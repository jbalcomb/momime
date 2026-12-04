java -version
# The client picks a UI scale to suit the screen; set MOMIME_UI_SCALE to choose one yourself, e.g. 1, 1.5 or 2
java -Xmx2048m ${MOMIME_UI_SCALE:+-Dsun.java2d.uiScale="$MOMIME_UI_SCALE"} -classpath lib/momime-client-${project.version}.jar:$(cat lib/classpaths/client-classpath-unix.txt):client/mods/* momime.client.MomClientKickOff client