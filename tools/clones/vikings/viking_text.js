// Everything the Vikings of the settlement say. Plain ASCII, edit freely, then run: /noppes script reload
// talks: lines alternate between the first and the second speaker.
//   who:  CC = two townsfolk, CF = townsperson then fighter, FF = two fighters
//   when: any, day, evening, night, rain
// {a} {b} = names of the speakers, {o} = somebody else of the village, {p} = the player, {j} = the jarl.
var TEXT = {
 // the watch on the towers and the general of the camp: {way} = where to, {far} = how many steps, {n} = how many, {p} = the player
 watch: {
  doubt: ['Hm? Something moves down there...', 'Hold on. Was that a deer?', 'Quiet. I saw snow fall from a branch.', 'There... no. Yes. Something walks.'],
  one: ['STRANGER TO THE {way}! {far} paces! Sound the horn!', 'It is {p}! {way} of the tower! To arms!', 'Lone wolf to the {way}! Wake the camp!', 'I see you, {p}! And in a moment so will all of Skarnvik!'],
  few: ['Armed men to the {way}! {n} of them! Sound the horn!', 'Spears in the snow, {way}! I count {n}!', 'Southerners! {far} paces to the {way}! Call Halvdan!'],
  host: ['A HOST! A host to the {way}! {n} spears and more behind them! Horn! HORN!', 'By Odin... {n} of them, to the {way}! Wake the jarl! Wake everyone!'],
  out: ['You heard the horn! Up, you lazy dogs! Open the gate!', 'Leave the soup! There is better sport outside!', 'Wolfgard! With me! They will not see the evening!'],
  called: ['The jarl calls! Wolfgard goes to war!', 'Axes, shields, and no weeping! Sigurd wants us at his side!', 'War at last! I had begun to fear I would die in bed!'],
  home: ['Enough. Home, wolves. The fire is waiting.', 'Nobody left to kill. Shameful. Home!', 'Back to camp! Whoever is last chops the wood!']
 },
 // the dead: {b} = who is buried
 funeral: {
  kin: ['I am kin of {b}. I heard. I came. Show me where the tools are.', 'My mother was a sister of {b}. Somebody must keep the fire going.', 'They say there is an empty bed here and too much work. I am good at both.', 'I walked nine days through the snow for {b}. I am staying.'],
  call: ['Lay down your work. We have dead to bury.', 'Come. The dead have waited long enough.'],
  open: ['Hel keeps the quiet ones, Odin the loud. Tonight both halls set out more cups.', 'Stand close. Nobody of Skarnvik goes into the ground alone.', 'The thread was cut. We do not ask the Norns why. We remember the cloth.'],
  warrior: ['{b} fell with a wound in front and none behind. Write that in the stone!', '{b}! The Valkyries argued over who might carry you.', 'I will make a verse of {b}, and it will be longer than any I made for a king.', 'Hold the bench for us, {b}. We bring the mead when our time comes.'],
  folk: ['{b} never asked for a war. The war came over our wall and asked for {b}.', '{b} had warm hands and an open door. The village is colder now.', 'No sword, no shield, and still {b} did not run. Remember that.', '{b} leaves work unfinished. We shall finish it together.'],
  weep: ['We shared bread only yesterday, {b}...', 'Sleep, {b}. We keep your fire burning.', 'It should have been me on that wall.', 'Whoever did this will bleed for {b}. I swear it on this stone.', 'Goodbye, old friend...', 'I still owe {b} a horn of mead.'],
  close: ['Cattle die, kinsmen die, and so shall we. But a good name does not die.', 'The earth has them, and the gods have the rest. Go home, and be kind to each other tonight.'],
  all: ['To Valhalla!', 'We remember!', 'Rest, friends.', 'Skarnvik remembers!'],
  day: ['It is so quiet without {b}.', 'I set out a cup for {b} this morning. Out of habit.', 'I keep looking round for {b}.', '{b} would have laughed at this snow.', 'I put a flower on the stone of {b}.', 'We should not have lost {b}. Not like that.', 'The skald is making a verse for {b}. He weeps while he does it.'],
  guard: ['For {b}. The next one who comes over that hill pays.', 'I sharpen my axe and think of {b}.', 'I should have stood beside {b}.', '{b} drinks with Odin now. Lucky dog.']
 },
 // the caravans between the two villages, and the towers on the road: {way} = where to
 trade: {
  go: ['Tie it down! Every sack that falls off comes out of your supper!', 'Off we go. Keep to the torches and keep your spears dry.', 'Move, donkey. The road does not walk itself.', 'If we are not back by dark, nobody gets my bed!'],
  arrive: ['Ho there! Grain, hides and sore feet!', 'We are here! Somebody bring something hot!', 'Look alive, the road has brought you a present!', 'All counted, nothing stolen. Well. Almost nothing.'],
  buy: ['Is that all? My grandmother carries more.', 'Fair is fair. Unload it over there.', 'I give you two for three.', 'That one is wet at the bottom, do not think I cannot see it.', 'Good stuff. Do not tell the others I said so.'],
  sell: ['Two for three? I walked past wolves with this!', 'Done. But you rob me with your eyes open.', 'Feel how heavy that is! That is honest weight!', 'For you, a price that makes my children cry.'],
  back: ['Sold, loaded, fed. Homeward, before the light goes!', 'Pack up! The donkeys know the way better than you do.', 'A good trade. Both sides complain.'],
  home: ['Home! Open the stores, we bring good things!', 'There and back and all toes still on.', 'Unload, then ale. In that order. Mostly.'],
  watch: ['Strangers on the road! {way}! To arms!', 'Somebody comes, {way}, and he is not one of ours! Horn!', 'Eyes {way}! Close the road!']
 },
 jobs: {
  'Smith': ['Iron remembers every blow. So do I.', 'A blade without a name is just a long knife.', 'Feed the forge, and the forge feeds the raid.', 'Hammer, tongs, fire. The gods need no more to make a world.', 'Bring me your dull axe and I will give it back angry.', 'The thralls dug good ore today. Look how it glows!'],
  'Mead-keeper': ['The mead is older than your beard, and far stronger!', 'Drink deep! Odin gave an eye for less than this.', 'Empty horns are bad luck. Hold still.', 'Who has been at the feast barrel? I count the taps, you know!', 'Honey, water, patience. The patience is the hard part.'],
  'Weaver': ['Wool from our own sheep, dyed red as a summer raid.', 'The Norns weave fate. I weave trousers. Only one of us gets thanked.', 'A good cloak has saved more men than a good shield.', 'Sit straight or the sail will come out crooked. Yes, you.', 'One more winter in that tunic and it will walk by itself.'],
  'Fisherman': ['The river is stiff as an old jarl, but the pike still bite.', 'Cut the hole, drop the line, tell no one where.', 'I once caught a fish as long as a longship! Well. As a short one.', 'Ran takes her share and leaves me mine.', 'Cold hands, full basket.'],
  'Herb-wife': ['Yarrow for the wound, angelica for the lungs, silence for the headache.', 'Chew this. Do not ask, just chew.', 'Under this snow sleeps half my medicine.', 'Berserkers! They bleed like barrels and complain like children.', 'Freya knows every root by name. I am still learning.'],
  'Skald': ['Hear me! No? Then hear me louder!', 'I need a word that rhymes with Sigurd. There is none. I have looked.', 'Cattle die, kinsmen die, but a good verse outlives them all.', 'In my song you will be taller. That costs one silver.', 'Tonight in the hall: the tale of the bear and the brave fool!'],
  'Herdswoman': ['The sow had a fine litter. Astrid will be pleased.', 'Easy now, easy. Not you, the cow.', 'Thralls! Mind the gate, or we shall be chasing pigs till Ragnarok!', 'Breed two, feed two, eat the rest. That is how one beats a winter.', 'A fed beast is meat, milk and warm feet.'],
  'Farmer': ['Barley under the snow, faith above it.', 'If it freezes again tonight I shall have words with Freyr.', 'A plough feeds more men than a sword. It just gets fewer songs.', 'Good black earth. The thralls turned it well.', 'I have buried three ploughs and one wife in this field. Do not ask.'],
  'Horse-master': ['Sleipnir had eight legs. These have four and still kick with six.', 'Never stand behind the grey one.', 'A horse knows a coward before the enemy does.', 'Hay in, dung out. The glory of the saddle!'],
  'Trader': ['Amber, furs, walrus ivory! And one slightly cursed ring.', 'In Miklagard I paid double for half of this!', 'For you? A friend\'s price. My friends pay well.', 'No, that is not silver. Bite it again.', 'I buy from kings and sell to better men.'],
  'Shipwright': ['Oak for the keel, pine for the mast, and a prayer for the rest.', 'The ice will break, and then we shall see who built a ship and who built a coffin.', 'She will ride the waves like a gull. A gull with forty shields.', 'Never whistle beside a new hull.', 'Tar in the beard. It never comes out. Never.'],
  'Seeress': ['The runes fell strangely this morning.', 'I saw a raven with no shadow. Lock your doors.', 'You want to know your death? No. Nobody does, afterwards.', 'The Norns are spinning fast today.', 'The river speaks under the ice. It says your name wrong.'],
  'Woodcarver': ['There is a dragon in this log. I only take away what is not dragon.', 'Every post in the hall has my mark. And one my thumb.', 'Oak argues. Pine only sighs.', 'The thralls fell them, I give them faces.'],
  'Tanner': ['You get used to the smell. Your friends do not.', 'Wolf for the jarl, goat for the rest.', 'A fine hide! The beast took good care of it.', 'Scrape, salt, stretch, swear. In that order.'],
  'Elder': ['In my day the winters were longer and the swords too.', 'I sailed with {j}\'s father. He snored like a storm.', 'I have seen eighty snows. This is not even a proper one.', 'Sit down, child, and I will tell you of the great serpent. Again.', 'My knee says snow. My knee has never lied.'],
  'Child': ['I am a berserker! Raaaah!', 'When I am big I shall have an axe bigger than Gunnar\'s!', 'I saw a troll! It was this big! It was maybe a goat.', 'You cannot catch me, slow-boots!', 'Did you bring me a dragon tooth?']
 },
 barks: {
  day: ['Thor\'s beard, it is cold!', 'A good day to be alive. Better than the other thing.', 'The hall roof needs new thatch.', 'Smoke from every hearth. That is how a village should look.', 'Astrid says the stores are filling.', 'Who left tracks across my clean snow?', 'The jarl walks early today.', 'By Odin\'s eye, there is always more work.', 'Wind from the north. My grandmother\'s wind.', 'The thralls are busy. Good. So should you be.'],
  evening: ['To the hall! To the hall!', 'I smell roast pig!', 'Save me a place by the fire!', 'The day is done and I am not. Mead!', 'Skal!', 'Somebody stop the skald before he starts.'],
  night: ['Zzz... row... row, you dogs...', 'The wolves are singing tonight.', 'Bar the door.', 'Sleep, before the frost giants notice.', 'Is that the wind?'],
  rain: ['Thor is in a mood.', 'Snow again! As if we had none.', 'Get the wool inside!', 'Under the roof, fools!', 'Hear that hammer up there?'],
  guardDay: ['Nothing passes this wall. Nothing!', 'My axe is bored.', 'Stand straight. The hersir is watching.', 'Tracks in the snow. Deer. Probably.', 'Shield up, eyes open.', 'Four hours on the wall. My beard is ice.', 'Let them come. The ravens are hungry.', 'I count three crows. A good sign, or lunch.'],
  guardNight: ['Who goes there? Speak, or bleed!', 'Eyes on the treeline.', 'Quiet. Too quiet.', 'The northern fire dances. The Valkyries are riding.', 'Keep the torches burning.', 'I heard a wolf. I hope it was a wolf.'],
  guardEvening: ['One horn. Only one. Maybe four.', 'Skal, brothers! To those in Valhalla!', 'Who wants to wrestle? Loser cleans the shields!', 'Eat well. A thin warrior dies thin.', 'Sing, skald, or I shall!'],
  hurt: ['Help! To arms!', 'Raiders! RAIDERS!', 'Odin, not today!', 'You will pay for that, dog!', 'Warriors! To me!'],
  guardHurt: ['Is that all you have?!', 'VALHALLA!', 'First blood is yours. The last is mine!', 'Shields! SHIELDS!', 'Good! I was falling asleep!']
 },
 // Whoever comes here unasked is an enemy.
 greet: {
  folk: ['Stranger! STRANGER IN THE VILLAGE!', 'Out! This is Skarnvik, not your barn!', 'Sound the horn! {p} is among the houses!', 'You are not one of ours. Run, {p}, while you have legs!', 'Hide the children! {p} is here!', 'Odin curse you, {p}! Gunnar! GUNNAR!'],
  folkNight: ['Thief! Thief in the night!', 'Wake up! WAKE UP! {p} creeps between the houses!'],
  guard: ['Halt! No foreign boot stands on this snow!', '{p}! You should have brought more men.', 'A guest without an oath is a corpse with a cloak!', 'Shields! It is {p}!', 'At last! I was dying of peace!'],
  guardNight: ['Who goes there? Never mind. DIE!', 'I smell a foreigner. {p}! Torches, here!']
 },
 chat: {
  folk: ['Skarnvik kneels to no king, and to you least of all.', 'Jarl {j} is our lord. You are only somebody who has not bled yet.', 'Get your hands off me, foreigner!', 'I have nothing to say to you. My brother has. He is bringing his axe.', 'We took this land from the ice. Do you think you can take it from us?', 'Leave the thralls, leave the cows and leave the village!'],
  guard: ['Talk to my axe. It listens better.', 'You came to Skarnvik alone? Brave. Stupid, but brave.', 'Gunnar pays a horn of mead for your head. Hold still.', 'A warrior needs three things: a sharp axe, a full belly and an enemy. Thank you for coming.', 'I took this scar at Lindisfarne. Where do you want yours?'],
  child: ['Mother! MOTHER! A foreigner!', 'My father will chop you into firewood!', 'I am not afraid of you! I am only running because I like running!']
 },
 talks: [
  {who: 'CC', when: 'day', l: ['Morning, {b}. Did you sleep?', 'With {o} snoring next door? Like a stone. In an avalanche.', 'You should hang a hammer of Thor over the door.', 'I should hang one over {o}.']},
  {who: 'CC', when: 'day', l: ['Have you seen the stores? Full to the rafters!', 'Astrid counted them twice. She smiled, {a}. She smiled!', 'By all the gods. Is she ill?', 'Hush. Enjoy it while it lasts.']},
  {who: 'CC', when: 'day', l: ['The thralls broke through to iron, they say.', 'Good. My knife is more rust than knife.', 'Torsten will want the first of it for axes.', 'Torsten wants the first of everything.']},
  {who: 'CC', when: 'day', l: ['How many piglets now?', 'I stopped counting at supper.', 'Before or after?', 'During.']},
  {who: 'CC', when: 'day', l: ['{o} owes me two skins and a day of work.', 'Then bring it before the thing.', 'I did. Now I owe him a goat.', 'You should let me speak next time.']},
  {who: 'CC', when: 'day', l: ['Do you think the ice will hold?', 'It held a horse yesterday.', 'And today?', 'Today it holds a hole the size of a horse.']},
  {who: 'CC', when: 'day', l: ['Did you hear that thunder last night?', 'That was {o} falling off the hall bench.', 'All the way?', 'Twice.']},
  {who: 'CC', when: 'any', l: ['The seeress looked at me this morning.', 'And?', 'She sighed.', 'Then finish your mending today, not tomorrow.']},
  {who: 'CC', when: 'any', l: ['My grandfather drank from the skull of his enemy.', 'Mine tried. It leaked.', 'You have to seal the eyes first.', 'Now you tell me.']},
  {who: 'CC', when: 'any', l: ['When the ice goes, I want to see the west.', 'Wet, green and full of monks.', 'And gold?', 'And gold. Bring me something shiny.']},
  {who: 'CC', when: 'any', l: ['What would you do with a chest of silver?', 'Bury it.', 'And then?', 'Forget where. It is a family custom.']},
  {who: 'CC', when: 'any', l: ['Is it true that {o} wrestled a bear?', 'It is true that {o} met a bear.', 'And who won?', 'The bear tells it differently.']},
  {who: 'CC', when: 'evening', l: ['Skal, {b}!', 'Skal, {a}! To the jarl!', 'To the cook!', 'To the pig, may he rest in me!']},
  {who: 'CC', when: 'evening', l: ['Pass me the bread.', 'Say please.', 'Pass me the bread or I sing.', 'Here is the bread! Here is all the bread!']},
  {who: 'CC', when: 'evening', l: ['A long day.', 'They are all long until they are your last.', 'You are merry tonight.', 'I have not had my mead yet.']},
  {who: 'CC', when: 'evening', l: ['Tell the one about the troll and the bishop.', 'There are children here, {a}.', 'They tell it better than you.', 'Then let them, and pour.']},
  {who: 'CC', when: 'night', l: ['Did you bar the door?', 'With oak and a prayer.', 'Which god?', 'All of them. It is a big door.']},
  {who: 'CC', when: 'rain', l: ['Even the ravens stay home today.', 'Wise birds. Why are we outside?', 'Because you said it would clear up.', 'I said it would end. Everything ends, {a}.']},
  {who: 'CF', when: 'day', l: ['Is the wall quiet, {b}?', 'As a grave. We dug it ourselves.', 'Cheerful as ever.', 'You sleep well because I do not. Be glad.']},
  {who: 'CF', when: 'day', l: ['Your axe has a notch.', 'That was a helmet.', 'And the man in it?', 'Has a notch as well.']},
  {who: 'CF', when: 'day', l: ['I mended your cloak, {b}.', 'It has flowers on it!', 'It had holes in it.', 'The enemy will laugh.', 'Then hit them while they do.']},
  {who: 'CF', when: 'any', l: ['When do you sail again?', 'When the jarl points and the ice lets go.', 'Bring me back a cooking pot.', 'I go for glory, and return with pots. Every year.']},
  {who: 'CF', when: 'evening', l: ['You eat like three men, {b}.', 'I fight like four. The village still wins.', 'And you drink like five.', 'That is only good manners.']},
  {who: 'CF', when: 'night', l: ['Is somebody out there?', 'Only the dark. It has not paid the toll yet.', 'Wake us if it does.', 'You will hear it scream.']},
  {who: 'FF', when: 'day', l: ['Gunnar wants the shield wall again at noon.', 'My arm still hurts from yesterday.', 'Which one?', 'The one holding you up, {a}.']},
  {who: 'FF', when: 'day', l: ['Ylva saw tracks beyond the ridge.', 'Men?', 'Wolves.', 'A pity. Wolves carry no silver.']},
  {who: 'FF', when: 'day', l: ['I have named my axe.', 'What this time?', 'Widow\'s Whisper.', 'Last month it was Gerda.']},
  {who: 'FF', when: 'any', l: ['How do you want to die?', 'Old, fat, and in somebody else\'s bed.', 'That is no way into Valhalla!', 'I shall take my axe to bed with me. To be safe.']},
  {who: 'FF', when: 'any', l: ['Hold your shield higher.', 'Then I cannot see.', 'You are not here to see. You are here to be a wall.', 'A wall with an itching nose.']},
  {who: 'FF', when: 'any', l: ['They say southerners fight in shiny pots.', 'Good. Pots ring when you hit them.', 'I love music.', 'We are cultured men, {a}.']},
  {who: 'FF', when: 'evening', l: ['To those who feast with Odin!', 'Skal! May they save us a bench!', 'A long one!', 'With a back. My back is not what it was.']},
  {who: 'FF', when: 'night', l: ['Did you hear that?', 'A branch.', 'There is no tree there.', 'Then get your shield, {a}.']},
  {who: 'FF', when: 'night', l: ['Look at the sky. Green fire.', 'The bridge is burning. The Valkyries ride home.', 'Do you think they see us?', 'Stand straight, in case they do.']},
  {who: 'FF', when: 'rain', l: ['My beard is frozen to my collar.', 'Then nobody can take your head.', 'You always find the good in things.', 'I find it. I do not keep it.']}
 ]
};
