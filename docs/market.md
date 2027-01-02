# Markets and things

Package `market/`. Needs coin (`education/Money`), so nothing but the treasures happens before it. `-Dmeatbox.market=off` turns all of it off; runs are then identical to those before it existed. Money is counted in days of a labourer's pay.

## Food

| Step | Rule |
|---|---|
| usual price | 25 % of a day's pay for a person's daily food in the Iron Age, 4 % today [guess, shaped by real-wage history] |
| today's price | usual price times scarcity: stores 10, 20, 30, 40, 50 % short of what is needed until the harvest make food 30, 80, 160, 280, 450 % dearer ([Davenant 1699](https://www.hetwebsite.net/het/essays/theorem/kingdavenant.htm)) |
| who sells | households with more than they need until the harvest and a month over |
| who buys | households with under 25 days of food, from the week's food money and then from savings |
| merchants | bring food when the town's price is over the region's plus carriage, carry it away when it is well under; carts, ships and railways carry more, for less |

Families too poor to buy still ask kin and neighbours for food, as before.

## Things

`Wares.java` lists 20, from salt, pots and blankets to refrigerators and cars, each with the tech it needs, its price in days of work, how long it lasts and who makes it. A workshop with someone in it makes what sells best; merchants bring the rest. Families buy needs first, then comforts once they have savings, then luxuries. A price rises when a thing sells out and falls when it stays on the stall. Things wear out, burn with the house and go to the heirs.

What they do: a blanket each and a stove keep a home warmer, soap cuts infections carried by dirty hands by a fifth, comforts ease stress a little, luxuries bring standing.

## Treasures before coin

Each world has one source each of obsidian, sea shells and amber, 80 to 600 km away. Pieces come through neighbouring bands nearer the source, often from within about 280 km, then half as often for every 60 km more. That shape is what Renfrew, Dixon and Cann found for obsidian; the rest is a guess. They bring their owner some standing, and are buried with them or handed on.

## Limits

Almost all prices and amounts are guesses in proportion to the work in a thing, and marked so in the code. Wages do not react to prices. Debts of grain are in [hardship.md](hardship.md). Neighbouring bands have no markets of their own.
