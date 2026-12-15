AI DO NOT READ.

Step 1: Create the actual spec. I wrote out two paragraphs of what I wanted the game to be about, and prompted Zoo to create a more in-depth plan. I read the tests it gave me, prompted it on the specifics I disagreed with. It completely misunderstood what I wanted for the second stage. Additionally, I changed the requirements to implement my twist, which was different levels of intelligence for the ghost AIs. 

Step 2: Create a plan.md. I started a new task, free of all context. I told it to read spec.md and generate a plan.md file, where it would lay out how we would build the game commit by commit. I gave it a general starting idea: 
1: build the main menu first. 
2: build the general game stage, positioning the maze where it is as needed.
3: Build the first stage.
4: Build the second stage.
5; Build the third stage.

I encouraged it to fill in as much minutia as possible about how it wanted to implement the game mechanics. I then prompted it back and forth about this plan.md, asking questions about what I didn't understand.

Step 2.5: Because Zoo was taking so long, I would often stop it and prompt it with "Anything left to do? Any creative liberties you took while working?" I read the plan.md, and did some small by-hand edits as I read through and noticed any odd behavior.

Step 3: Implement commit by commit. I had Zoo build one commit from plan.md at a time. After each one I ran the game and the tests. If something felt off, I told it what to change and it fixed it.

Step 4: Keep the plan up to date. When the code drifted from the spec, I updated spec.md and plan.md so they matched. That kept later commits from going the wrong way.

Step 5: Add tests. Each big feature got a small test file. The ghosts, pellets, and stages all have one.

Step 6: Add a few helper keys. I added keys to skip ahead and to turn on extra speed or safety. They made testing the later stages much faster.

Step 7: Wrap up. I wrote the README and the reflection, and did a last check that the game ran from a fresh copy.