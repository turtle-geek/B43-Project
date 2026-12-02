cd pgsample
mvn compile

#
# Op 1: run with maven
#
#
# mvn exec:java -Dexec.mainClass="b43.Main"

#
# Op 2: run with java
#
#
cd target/classes
java -cp .:$HOME/.m2/repository/org/postgresql/postgresql/42.7.12/postgresql-42.7.12.jar b43.Main

