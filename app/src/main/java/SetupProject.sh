mvn archetype:generate -DgroupId=b43 -DartifactId=pgsample -DarchetypeArtifactId=maven-archetype-quickstart -DinteractiveMode=false
cp Main.xml pgsample/pom.xml
cp *.java pgsample/src/main/java/b43/
rm pgsample/src/main/java/b43/App.java
