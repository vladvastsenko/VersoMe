"""Generate the versioned EN/RU development catalog from authored content."""
import json
from pathlib import Path
import random

def lt(en,ru): return {"en":en,"ru":ru}
def char(id,name,symbol,rarity,traits,fields):
    keys=["type","origin","biography","power","strength","weakness","mission"]
    return dict(id=id,name=name,symbol=symbol,rarity=rarity,traits=traits,**{k:lt(*v) for k,v in zip(keys,fields)})

worlds=[]
def add(id,title,symbol,color,characters,questions):
    # Every scenario has four genuinely distinct approaches. Small bounded variation
    # stops the same answer-position archetype from acting as a hidden answer key.
    rng=random.Random(id+"-v1")
    bases=[[4,1,4,2,2,2],[2,4,1,1,4,4],[2,2,2,4,1,0],[1,1,1,1,4,0]]
    qs=[]
    for index,(prompt,options) in enumerate(questions):
        answers=[]
        for n,option in enumerate(options):
            weights=[max(0,min(4,v+rng.choice([-1,0,0,0,1]))) for v in bases[n]]
            answers.append(dict(id=f"{id}-q{index+1:02}-a{n+1}",text=lt(*option),weights=weights))
        qs.append(dict(id=f"{id}-q{index+1:02}",text=lt(*prompt),answers=answers))
    # Derive authored archetype profiles against all questions, then store as immutable catalog properties.
    for n,c in enumerate(characters):
        values=[]
        for axis in range(6):
            lo=sum(min(a["weights"][axis] for a in q["answers"]) for q in qs)
            hi=sum(max(a["weights"][axis] for a in q["answers"]) for q in qs)
            total=sum(q["answers"][n]["weights"][axis] for q in qs)
            values.append(int((total-lo)*100/(hi-lo)) if hi!=lo else 50)
        c["traits"]=values
    worlds.append(dict(id=id,title=lt(*title),symbol=symbol,color=color,characters=characters,questions=qs))

add("aliens",("Aliens","Пришельцы"),"👽","#52E7F2",[
char("alien-ziblo","Ziblo Quark","👽","rare",[],[
("Quasipod","Квазипод"),("Plumora-7","Плюмора-7"),("A lost-and-found officer who misplaced his own planet.","Сотрудник бюро находок, однажды потерявший собственную планету."),
("Find missing objects across dimensions.","Находит потерянные вещи в других измерениях."),("Ingenious fixes","Изобретательность"),("Forgets what he was looking for.","Забывает, что искал."),("Find where all the missing socks go.","Выяснить, куда исчезают вторые носки.")]),
char("alien-vrek","Vrek Dynamo","🛸","epic",[],[
("Comet nomad","Кометный кочевник"),("Orbit of Nivalon","Орбита Нивалона"),("A retired meteor racing champion who still takes the scenic route through asteroids.","Бывший чемпион гонок на метеорах, который до сих пор выбирает путь через астероиды."),
("Turns detours into shortcuts.","Превращает объезды в короткий путь."),("Daring improvisation","Смелая импровизация"),("Treats every warning light as decoration.","Считает предупреждающие лампочки декором."),("Win a race with a shopping cart.","Выиграть гонку на тележке из супермаркета.")]),
char("alien-melu","Melu Orbit","🌱","common",[],[
("Cloud gardener","Облачный садовник"),("Lush Nebula","Пышная туманность"),("The first ambassador to settle a space dispute with soup.","Первый посол, решивший космический спор с помощью супа."),
("Grows gardens in zero gravity.","Выращивает сады в невесомости."),("Keeps everyone together","Объединяет всех"),("Apologizes to automatic doors.","Извиняется перед автоматическими дверями."),("Plant a garden on every passing comet.","Разбить сад на каждой пролетающей комете.")]),
char("alien-unol","Unol Veil","🌙","legendary",[],[
("Quiet lunar wanderer","Тихий лунный странник"),("The Ninth Hollow","Девятая пустота"),("Lives in an abandoned observation dome and collects the sound of starlight.","Живёт в заброшенной обсерватории и коллекционирует звук звёздного света."),
("Can hide entire rooms from noise.","Прячет целые комнаты от шума."),("Patient observation","Терпеливая наблюдательность"),("Ignores incoming calls for three centuries.","Не отвечает на звонки по три столетия."),("Invent the universe's quietest doorbell.","Изобрести самый тихий звонок во Вселенной.")])
],[
(("You land on Earth and forget why. What now?","Вы прилетели на Землю и забыли зачем. Что дальше?"),[("Open a pizzeria with anti-gravity ovens.","Открыть пиццерию с антигравитационными печами."),("Declare Earth my weekend cottage.","Объявить Землю своей дачей."),("Make a friend and ask for directions.","Подружиться с кем-нибудь и спросить дорогу."),("Watch quietly until I remember.","Тихо наблюдать, пока не вспомню.")]),
(("Your ship speaks only in riddles.","Корабль разговаривает только загадками."),[("Build a riddle translator.","Собрать переводчик загадок."),("Answer with an even worse riddle.","Ответить ещё более нелепой загадкой."),("Ask the crew to help interpret it.","Попросить экипаж помочь с расшифровкой."),("Switch it to silent mode.","Включить беззвучный режим.")]),
(("An alien market sells impossible objects.","На инопланетном рынке продают невозможные предметы."),[("Buy a reverse toaster and dissect it.","Купить обратный тостер и разобрать его."),("Trade a moon for a pocket storm.","Обменять луну на карманную бурю."),("Bring home gifts for everyone.","Привезти всем подарки."),("Leave with nothing but a good view.","Уйти ни с чем, но с красивым видом.")]),
(("You meet a creature that has never laughed.","Вы встретили существо, которое никогда не смеялось."),[("Invent a joke generator.","Изобрести генератор шуток."),("Perform a ridiculous zero-gravity stunt.","Устроить нелепый трюк в невесомости."),("Tell a kind story and share a snack.","Рассказать добрую историю и поделиться закуской."),("Let it enjoy the silence.","Дать ему насладиться тишиной.")]),
(("The galaxy runs out of coffee.","В галактике закончился кофе."),[("Synthesise coffee from stardust.","Синтезировать кофе из звёздной пыли."),("Race to the last coffee planet.","Помчаться к последней кофейной планете."),("Organize a galaxy-wide tea party.","Организовать всегалактическое чаепитие."),("Take a long nap.","Долго поспать.")]),
(("Your passport says you are a moon.","В паспорте написано, что вы — луна."),[("Debug the identity scanner.","Исправить сканер личности."),("Demand my own orbit immediately.","Немедленно потребовать собственную орбиту."),("Ask an official to help fix it.","Попросить чиновника помочь."),("Keep the passport. Moons have fewer meetings.","Оставить паспорт. У лун меньше совещаний.")]),
(("You find a tiny planet in your pocket.","Вы нашли в кармане крошечную планету."),[("Set up a tiny research station.","Устроить миниатюрную исследовательскую станцию."),("Take it on an interstellar tour.","Возить её по галактике."),("Grow a tiny park for its inhabitants.","Вырастить парк для её жителей."),("Put it somewhere peaceful.","Положить в спокойное место.")]),
(("A wormhole opens in your kitchen.","На кухне открылась кротовая нора."),[("Measure it with a kitchen scale.","Измерить её кухонными весами."),("Jump through with a suitcase.","Прыгнуть внутрь с чемоданом."),("Invite the neighbours to look.","Позвать соседей посмотреть."),("Close the kitchen door and read.","Закрыть дверь кухни и почитать.")]),
(("Your spaceship has a new pet.","На корабле появился новый питомец."),[("Build it a clever automatic feeder.","Сделать умную автоматическую кормушку."),("Teach it to pilot the ship.","Научить его пилотировать корабль."),("Give it a name and a cosy bed.","Дать имя и уютную лежанку."),("Let it choose its own hiding spot.","Позволить ему выбрать укрытие.")]),
(("The galactic council invites you to speak.","Галактический совет приглашает вас выступить."),[("Demonstrate an invention.","Показать изобретение."),("Propose an annual hoverboard race.","Предложить ежегодную гонку на ховербордах."),("Suggest a universal day of kindness.","Предложить вселенский день доброты."),("Send a polite written note instead.","Вместо этого отправить вежливую записку.")]),
(("Your fuel gauge shows a smiley face.","Указатель топлива показывает смайлик."),[("Open the diagnostics panel.","Открыть диагностику."),("Trust the smiley and accelerate.","Довериться смайлику и нажать газ."),("Ask a mechanic for help.","Попросить помощи механика."),("Park and wait for a clear reading.","Припарковаться и дождаться ясных показаний.")]),
(("You get a free day on a strange moon.","У вас свободный день на странной луне."),[("Explore its unusual geology.","Изучить необычную геологию."),("Try every strange activity.","Попробовать все необычные занятия."),("Share a picnic with the locals.","Устроить пикник с местными."),("Sit under the stars without a plan.","Посидеть под звёздами без плана.")])
])

add("robots",("Future robots","Роботы будущего"),"🤖","#B792FF",[
char("robot-bolt","Bolt-404","🤖","epic",[],[
("Self-learning repair droid","Самообучающийся робот-ремонтник"),("Mekaron satellite factory","Завод на спутнике Мекарон"),("Gained a mind of his own after a botched update.","Обрёл сознание после неудачного обновления."),("Makes broken machinery work again.","Заставляет сломанную технику снова работать."),("Resourceful tinkering","Находчивый ремонт"),("Cannot switch himself off.","Не умеет выключаться."),("Find whoever invented the Update Later button.","Найти создателя кнопки «Обновить позже».")]),
char("robot-zip","Zip Voltage","⚡","rare",[],[
("Courier automaton","Автоматон-курьер"),("Velocity Yard","Станция Велосити"),("Delivered a parcel before it was ordered and caused a minor calendar crisis.","Доставил посылку до заказа и устроил небольшой календарный кризис."),("Accelerates routine tasks.","Ускоряет рутинные дела."),("Fearless momentum","Неудержимая энергия"),("Always presses the wrong lift button.","Всегда нажимает не ту кнопку лифта."),("Deliver a pizza to yesterday.","Доставить пиццу во вчерашний день.")]),
char("robot-bella","Bella Brass","🛠️","common",[],[
("Companion service bot","Робот-помощник"),("Copper Gardens","Медные сады"),("Quit customer service to teach other bots how to be polite.","Ушла из службы поддержки, чтобы научить роботов вежливости."),("Recharges others with compliments.","Заряжает других комплиментами."),("Teamwork","Командная работа"),("Says sorry to broken printers.","Извиняется перед сломанными принтерами."),("Give every robot a good day.","Подарить каждому роботу хороший день.")]),
char("robot-echo","Echo Null","🛰️","legendary",[],[
("Silent archive machine","Бесшумная архивная машина"),("Station Zero Glass","Станция Нулевое стекло"),("Maintains the galaxy's smallest library, one memory at a time.","Хранит самую маленькую библиотеку галактики, по одному воспоминанию."),("Compresses noisy rooms into silence.","Сжимает шумные комнаты до тишины."),("Precise focus","Точная концентрация"),("Never understands group chats.","Не понимает групповые чаты."),("Archive the sound of a perfect afternoon.","Сохранить звук идеального дня.")])
],[
(("You discover a new button on your body.","Вы обнаружили новую кнопку на своём корпусе."),[("Read its wiring diagram.","Изучить схему проводки."),("Press it dramatically.","Нажать её с драматическим видом."),("Ask a trusted robot to check.","Попросить знакомого робота проверить."),("Cover it until I have time.","Закрыть её до появления свободного времени.")]),
(("Your charger is occupied.","Ваша зарядка занята."),[("Build a second charger.","Сделать вторую зарядку."),("Enter an emergency solar race.","Устроить экстренную гонку за солнечным светом."),("Offer to share the charger.","Предложить зарядиться по очереди."),("Go into low-power mode.","Перейти в энергосбережение.")]),
(("A firmware update teaches you to whistle.","Обновление научило вас свистеть."),[("Explore the new sound settings.","Изучить настройки звука."),("Start a robot parade.","Устроить парад роботов."),("Teach the tune to a friend.","Научить мелодии друга."),("Turn the function off.","Отключить функцию.")]),
(("A toaster asks you for career advice.","Тостер просит совета по карьере."),[("Design a better heating algorithm.","Разработать алгоритм нагрева."),("Send it to a bread competition.","Отправить его на конкурс хлеба."),("Help it discover its own goals.","Помочь ему найти свою цель."),("Recommend a quiet kitchen.","Посоветовать тихую кухню.")]),
(("Humans mistake you for a vending machine.","Люди приняли вас за торговый автомат."),[("Build an accurate display label.","Сделать точную табличку."),("Dispense confetti.","Выдать конфетти."),("Politely explain the misunderstanding.","Вежливо объяснить недоразумение."),("Move to a quieter corner.","Перейти в тихий угол.")]),
(("You have one unused storage slot.","У вас один свободный слот памяти."),[("Store a toolbox of inventions.","Сохранить набор изобретений."),("Save a thrilling travel map.","Сохранить карту приключений."),("Keep messages from friends.","Сохранить сообщения друзей."),("Leave it empty for peace of mind.","Оставить пустым для спокойствия.")]),
(("Your robotic arm turns into a spoon.","Ваша роботизированная рука превратилась в ложку."),[("Reverse-engineer the transformation.","Изучить устройство превращения."),("Enter a soup speed contest.","Участвовать в соревновании по скорости поедания супа."),("Cook soup for the team.","Сварить суп для команды."),("Sit and quietly eat soup.","Тихо посидеть и поесть суп.")]),
(("Your boss is a refrigerator.","Ваш начальник — холодильник."),[("Improve its temperature controls.","Улучшить управление температурой."),("Propose an office dance battle.","Предложить танцевальный баттл."),("Ask how the team can help.","Спросить, чем команда может помочь."),("Work quietly and go home early.","Тихо работать и уйти домой пораньше.")]),
(("What should a robot do on vacation?","Чем роботу заняться в отпуске?"),[("Explore an abandoned workshop.","Исследовать заброшенную мастерскую."),("Race on a magnetic track.","Гонять по магнитной трассе."),("Visit old friends.","Навестить старых друзей."),("Rest in a silent observatory.","Отдохнуть в тихой обсерватории.")]),
(("A bug in your software makes flowers glow.","Ошибка программы заставляет цветы светиться."),[("Investigate and reproduce it.","Исследовать и воспроизвести ошибку."),("Create a surprise light festival.","Устроить внезапный фестиваль света."),("Share glowing flowers with neighbours.","Поделиться цветами с соседями."),("Keep a single flower for my desk.","Оставить один цветок на столе.")]),
(("You are offered an unlimited accessory.","Вам предлагают любую дополнительную деталь."),[("Choose a modular tool arm.","Выбрать модульную руку-инструмент."),("Choose rocket skates.","Выбрать ракетные коньки."),("Choose a hug-safe soft shell.","Выбрать мягкий корпус для объятий."),("Choose noise cancellation.","Выбрать шумоподавление.")]),
(("A meeting lasts thirteen hours.","Совещание продолжается тринадцать часов."),[("Create an automatic concise summary.","Создать автоматическое краткое резюме."),("Challenge everyone to a break-time race.","Устроить гонку во время перерыва."),("Suggest a break and snacks.","Предложить перерыв и закуски."),("Set my status to offline.","Установить статус «не в сети».")])
])

add("wizards",("Wizards","Волшебники"),"🧙","#FFC65C",[
char("wizard-tinka","Tinka Spark","✨","rare",[],[
("Spell tinkerer","Изобретатель заклинаний"),("Clockroot Alley","Переулок Часового корня"),("Repaired a wand with a teaspoon and a very good idea.","Починила палочку чайной ложкой и очень хорошей идеей."),("Recycles failed spells.","Перерабатывает неудачные заклинания."),("Imagination","Воображение"),("Creates extra paperwork by accident.","Случайно создаёт лишние документы."),("Make a spell that fixes squeaky chairs.","Создать заклинание против скрипящих стульев.")]),
char("wizard-grum","Grum Whirl","🌪️","epic",[],[
("Storm improviser","Импровизатор бурь"),("Whistling Peak","Свистящая вершина"),("Was banned from a wizard library for racing flying books.","Был изгнан из библиотеки за гонки на летающих книгах."),("Makes wind obey dramatic gestures.","Подчиняет ветер драматическим жестам."),("Bravery","Смелость"),("Cannot whisper.","Не умеет шептать."),("Teach a cloud to do a loop.","Научить облако делать мёртвую петлю.")]),
char("wizard-olva","Olva Hearth","🍵","common",[],[
("Hearth mage","Маг домашнего очага"),("The Warm Lantern","Тёплый фонарь"),("Resolved a castle haunting with biscuits and a comforting conversation.","Прекратила нашествие привидений в замке печеньем и душевной беседой."),("Makes any room feel cosy.","Делает любое помещение уютным."),("Kindness","Доброта"),("Overfeeds magical guests.","Перекармливает волшебных гостей."),("Open a cafe where spells never burn the toast.","Открыть кафе, где заклинания не сжигают тосты.")]),
char("wizard-morvi","Morvi Mist","🍄","legendary",[],[
("Mist mushroom mage","Туманный грибомаг"),("Forest of Lost Minutes","Лес потерянных минут"),("Invented a spell that postpones Monday.","Изобрёл заклинание, позволяющее отложить понедельник."),("Bends small pockets of time.","Управляет небольшими отрезками времени."),("Calmness","Спокойствие"),("Chronically late.","Хронически опаздывает."),("Extend every weekend.","Увеличить продолжительность выходных.")])
],[
(("A spell turns your breakfast into a frog.","Заклинание превратило ваш завтрак в лягушку."),[("Work out which syllable went wrong.","Выяснить, в каком слоге была ошибка."),("Teach it a spectacular leap.","Научить её эффектному прыжку."),("Make a comfy little pond.","Устроить уютный прудик."),("Postpone breakfast until tomorrow.","Отложить завтрак до завтра.")]),
(("You inherit a suspiciously small castle.","Вам достался подозрительно маленький замок."),[("Install expandable rooms.","Установить расширяющиеся комнаты."),("Turn it into a flying castle.","Превратить его в летающий замок."),("Invite friends to decorate it.","Позвать друзей его украсить."),("Enjoy having fewer rooms to clean.","Порадоваться, что меньше комнат убирать.")]),
(("Your spellbook only opens on Thursdays.","Книга заклинаний открывается только по четвергам."),[("Examine the lock.","Изучить замок."),("Declare every day Thursday.","Объявить каждый день четвергом."),("Ask the librarian for another book.","Попросить у библиотекаря другую книгу."),("Wait until Thursday.","Подождать четверга.")]),
(("A dragon wants to borrow your hat.","Дракон хочет одолжить вашу шляпу."),[("Create an adjustable enchanted hat.","Сделать регулируемую волшебную шляпу."),("Bet it cannot wear the hat while flying.","Поспорить, что он не сможет летать в шляпе."),("Find it a hat of its own.","Найти для него отдельную шляпу."),("Pretend the hat is on holiday.","Сказать, что шляпа в отпуске.")]),
(("You have one free magical favour.","У вас одно бесплатное волшебное желание."),[("Invent a tool for endless experiments.","Изобрести инструмент для бесконечных опытов."),("Fly around the moon.","Облететь луну."),("Give everyone a delicious meal.","Угостить всех вкусным обедом."),("Have a whole day without interruptions.","Получить целый день без помех.")]),
(("A ghost interrupts your tea.","Привидение прерывает ваше чаепитие."),[("Make a device to hear it clearly.","Сделать устройство, чтобы его услышать."),("Suggest a spooky obstacle course.","Предложить жуткую полосу препятствий."),("Pour it a cup.","Налить ему чашку чая."),("Politely finish my tea first.","Вежливо сначала допить чай.")]),
(("Your wand refuses to perform a spell.","Палочка отказывается выполнять заклинание."),[("Inspect its magical core.","Изучить её магическое ядро."),("Challenge it to a duel of tricks.","Вызвать её на состязание трюков."),("Ask what is bothering it.","Спросить, что её беспокоит."),("Give it a day off.","Дать ей выходной.")]),
(("A potion grants you one unusual appliance.","Зелье дарит вам один необычный прибор."),[("A screwdriver that understands spells.","Отвёртку, понимающую заклинания."),("A toaster that launches fireworks.","Тостер, запускающий фейерверки."),("A kettle that cheers people up.","Чайник, поднимающий настроение."),("A clock that hides meetings.","Часы, скрывающие совещания.")]),
(("A magical exam begins in five minutes.","Волшебный экзамен начнётся через пять минут."),[("Construct a clever memory spell.","Создать полезное заклинание памяти."),("Make a dramatic entrance.","Эффектно появиться."),("Help nervous classmates.","Подбодрить волнующихся одноклассников."),("Find a quiet spot and breathe.","Найти тихое место и подышать.")]),
(("Your broom takes an unexpected detour.","Метла неожиданно свернула с маршрута."),[("Check the enchanted navigation.","Проверить магическую навигацию."),("Turn the trip into an adventure.","Превратить поездку в приключение."),("Look for someone who needs a lift.","Найти того, кому нужно подвезти."),("Enjoy the scenery.","Наслаждаться пейзажем.")]),
(("A bookshelf begins to sing.","Книжная полка начала петь."),[("Discover the mechanism behind it.","Выяснить, как это устроено."),("Organize a bookshelf concert.","Устроить концерт книжных полок."),("Sing along with friends.","Спеть вместе с друзьями."),("Ask for a quieter song.","Попросить песню потише.")]),
(("The academy declares a day without magic.","Академия объявила день без магии."),[("Build useful gadgets by hand.","Сделать полезные приспособления вручную."),("Organize an absurd tournament.","Организовать абсурдный турнир."),("Have a shared picnic.","Устроить общий пикник."),("Sleep until lunchtime.","Поспать до обеда.")])
])

path=Path(__file__).resolve().parents[1]/"app/src/main/assets/catalog.json"
if __name__ == "__main__":
    if path.exists() and json.loads(path.read_text())["version"] > 1:
        raise SystemExit("Extended catalog present; use extend_catalog.py instead.")
    path.write_text(json.dumps({"version":1,"universes":worlds}, ensure_ascii=False, indent=2)+"\n",encoding="utf-8")
