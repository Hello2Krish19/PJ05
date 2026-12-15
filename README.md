PJ05 Pac-Man Revenge

A Java Swing maze game. It starts as normal Pac-Man and turns into a revenge story.

Requirements
Java 11 or newer. No Maven or Gradle.

How to run
cd src
javac -d ../out Main.java
java -cp ../out Main

Controls
Arrow keys or WASD to move.
R to restart.

How to run tests
cd src
javac -d ../out -cp lib/junit-platform-console-standalone-1.10.2.jar Main.java tests/*.java
java -jar lib/junit-platform-console-standalone-1.10.2.jar -cp ../out --scan-classpath

Gameplay
Stage 1: eat every pellet and dodge three ghosts. Each ghost thinks differently.
Stage 2: you turn red. Catch all nine ghosts.
Final: reach the safe square, restore the pellets, then face the ending.