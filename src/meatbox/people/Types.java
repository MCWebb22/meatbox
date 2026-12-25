package meatbox.people;

/**
 * =============================================================================
 *  TYPES  -  the 16 Myers-Briggs personality types and how each one acts here.
 * =============================================================================
 *  A catalogue in the style of the condition and tech catalogues: one t(...) line
 *  per type, and docs/personality-catalogue.md is generated from it
 *  (java -cp out meatbox.people.PeopleCatalogue personality > docs/personality-catalogue.md).
 *
 *  SOURCES
 *   - 16Personalities (16personalities.com), studied in full in November 2026:
 *     the 16 type pages with their strengths and weaknesses, and the 16
 *     "Assertive vs Turbulent" articles that make the 32 variants. Their model
 *     has five scales: Energy (Introverted/Extraverted), Mind (Observant/
 *     iNtuitive), Nature (Thinking/Feeling), Tactics (Judging/Prospecting) and
 *     Identity (Assertive/Turbulent); four Roles (Analysts NT, Diplomats NF,
 *     Sentinels SJ, Explorers SP) and four Strategies (Confident Individualism
 *     I-A, People Mastery E-A, Constant Improvement I-T, Social Engagement E-T).
 *     Nicknames and the strength/weakness labels are theirs; every description
 *     below is a paraphrase, not their text.
 *   - Myers-Briggs theory proper (Myers, "Gifts Differing", 1980; MBTI Manual,
 *     3rd ed., 1998): the cognitive function order of each type (dominant,
 *     auxiliary, tertiary, inferior) and the US type frequencies [src~].
 *   - Quenk, "Was That Really Me?" (2002): how each type acts "in the grip" of
 *     its inferior function under heavy stress [src~].
 *   16Personalities is not the official MBTI: its letters are trait scales built
 *   on the Big Five. The sim uses its scales and variants (which is what the
 *   request named) and borrows the function stacks and grip from MBTI theory.
 *
 *  HOW A TYPE ACTS IN THE SIM (all [tune], chosen to follow the descriptions)
 *   goal %     how much more or less they lean to each job and pastime, 100 = no
 *              lean: water, forage, hunt, farm, chop, build, craft, gather,
 *              trade, socialise, explore
 *   stress %   how much stress a hard day leaves (INFJ "prone to burnout" 125)
 *   restAt     tiredness they push on past before resting (+ = pushes on)
 *   sticky %   how strongly they finish what they started (ISTJ 160, ENTP 60)
 *   altruism % how much the tribe's store, rather than their own hunger,
 *              drives food and water work
 *   grief %    how hard a death in the family hits
 *   anger      added to aggression (ENTJ "stubborn and dominant" +600)
 */
public final class Types {
    private Types() {}

    public static final int ANALYST = 0, DIPLOMAT = 1, SENTINEL = 2, EXPLORER = 3;
    public static final String[] ROLE = {"Analyst", "Diplomat", "Sentinel", "Explorer"};
    public static final String[] ROLE_WHAT = {
        "rational, independent and strategic; more interested in what works than in pleasing everyone",
        "empathic and cooperative; the peacemakers and counsellors of the group",
        "practical and dutiful; they keep order, keep stores and keep promises",
        "spontaneous and hands-on; quick in a crisis and masters of tools"};
    public static final String[] STRATEGY = {"Confident Individualism", "People Mastery", "Constant Improvement", "Social Engagement"};
    public static final String[] STRATEGY_WHAT = {
        "rely on their own skills, care little what others think",
        "seek people out and are at ease leading them, without needing their approval",
        "quiet perfectionists who work hard and worry about how well they did",
        "sociable, restless and success-driven; feel both highs and lows strongly and care about standing"};

    /** Goal columns of the goal % table. */
    public static final int W_WATER = 0, W_FORAGE = 1, W_HUNT = 2, W_FARM = 3, W_CHOP = 4, W_BUILD = 5, W_CRAFT = 6,
                            W_GATHER = 7, W_TRADE = 8, W_SOCIAL = 9, W_EXPLORE = 10, NW = 11;
    public static final String[] W_NAME = {"water", "forage", "hunt", "farm", "chop", "build", "craft", "gather", "trade", "socialise", "explore"};

    /** What the inferior function does under heavy stress (Quenk). */
    public static final int GRIP_SE = 0, GRIP_NE = 1, GRIP_SI = 2, GRIP_NI = 3, GRIP_TE = 4, GRIP_TI = 5, GRIP_FE = 6, GRIP_FI = 7;
    public static final String[] GRIP_WHAT = {
        "inferior Se: drops their plans for the senses: overdoes food and risk, fixates on outside details",
        "inferior Ne: catastrophises; every small sign means disaster is coming",
        "inferior Si: withdraws and broods, fixes on aches and pains, feels flat and old",
        "inferior Ni: dark forebodings about the future; reads hidden bad intent into others",
        "inferior Te: turns harshly critical and drives themselves through task after task",
        "inferior Ti: nit-picking, cold judgements of others, confused by their own reasoning",
        "inferior Fe: emotional outbursts, sudden need to be reassured they are liked",
        "inferior Fi: feels unappreciated and hurt; anger or tears they do not understand"};

    public record Type(int id, String code, String nick, int role, String[] stack, int grip,
                       String acts, String[] strengths, String[] weaknesses, double usPct,
                       int[] goal, int stress, int restAt, int sticky, int altruism, int grief, int anger) {
        /** The type's role name (Analyst, Diplomat, Sentinel, Explorer). */
        public String roleName() { return ROLE[role]; }
    }

    public static final Type[] ALL = new Type[16];

    /** Type index from the four letters: E=8, N=4, T=2, J=1. */
    public static int index(boolean e, boolean n, boolean t, boolean j) { return (e ? 8 : 0) | (n ? 4 : 0) | (t ? 2 : 0) | (j ? 1 : 0); }

    private static void t(String code, String nick, String stack, String acts, String strengths, String weaknesses, double usPct,
                          int[] goal, int stress, int restAt, int sticky, int altruism, int grief, int anger) {
        boolean e = code.charAt(0) == 'E', n = code.charAt(1) == 'N', th = code.charAt(2) == 'T', j = code.charAt(3) == 'J';
        int role = n ? (th ? ANALYST : DIPLOMAT) : (j ? SENTINEL : EXPLORER);
        String[] st = stack.split(" ");
        int grip = switch (st[3]) {
            case "Se" -> GRIP_SE; case "Ne" -> GRIP_NE; case "Si" -> GRIP_SI; case "Ni" -> GRIP_NI;
            case "Te" -> GRIP_TE; case "Ti" -> GRIP_TI; case "Fe" -> GRIP_FE; default -> GRIP_FI;
        };
        int id = index(e, n, th, j);
        ALL[id] = new Type(id, code, nick, role, st, grip, acts, strengths.split(", "), weaknesses.split(", "), usPct,
                goal, stress, restAt, sticky, altruism, grief, anger);
    }

    /** Shorthand for an int[] in the type table. */
    private static int[] g(int... v) { return v; }

    static {
        //   code   nickname        functions        how they act                                                strengths / weaknesses (16Personalities labels)    US %
        //   goal %: water forage hunt farm chop build craft gather trade social explore | stress restAt sticky altruism grief anger
        t("INTJ", "Architect", "Ni Te Fi Se",
          "Plans several moves ahead and trusts their own judgement over custom. Happiest perfecting a tool or a building; finds small talk pointless and says so.",
          "Rational, Informed, Independent, Determined, Curious, Original",
          "Arrogant, Dismissive of Emotions, Overly Critical, Combative, Socially Clueless", 2.1,
          g(90, 90, 95, 90, 90, 120, 135, 105, 115, 70, 110), 110, 0, 140, 90, 90, 300);
        t("INTP", "Logician", "Ti Ne Si Fe",
          "Lives in their head, taking things apart to see how they work. Starts many projects and drifts off when the puzzle is solved; honest to the point of tactless.",
          "Analytical, Original, Open-Minded, Curious, Honest",
          "Disconnected, Insensitive, Dissatisfied, Overthinkers, Impatient", 3.3,
          g(85, 90, 90, 85, 85, 105, 140, 105, 110, 75, 125), 105, -10, 70, 90, 90, 0);
        t("ENTJ", "Commander", "Te Ni Se Fi",
          "Takes charge of any job worth doing and drives others to finish it. Sees a challenge as fun, rests too little, and runs over feelings on the way.",
          "Efficient, Energetic, Self-Confident, Strong-Willed, Strategic Thinkers, Charismatic and Inspiring",
          "Stubborn and Dominant, Intolerant, Impatient, Arrogant, Poor Handling of Emotions, Cold and Ruthless", 1.8,
          g(95, 95, 105, 100, 100, 135, 105, 100, 130, 95, 100), 95, 20, 140, 85, 85, 600);
        t("ENTP", "Debater", "Ne Ti Fe Si",
          "Quick, curious and contrary: argues for the fun of it and chases every new idea. Bored by routine chores, brilliant at a new problem.",
          "Knowledgeable, Quick Thinkers, Original, Excellent Brainstormers, Charismatic, Energetic",
          "Very Argumentative, Insensitive, Intolerant, Can Find It Difficult to Focus, Dislike Practical Matters", 3.2,
          g(85, 95, 110, 85, 90, 105, 115, 100, 110, 115, 140), 95, 0, 60, 90, 90, 500);
        t("INFJ", "Advocate", "Ni Fe Ti Se",
          "Quietly driven by a sense of purpose and by other people's suffering. Gives too much, keeps their own feelings closed, and burns out.",
          "Insightful, Principled, Passionate, Altruistic, Creative",
          "Sensitive to Criticism, Reluctant to Open Up, Perfectionistic, Avoiding the Ordinary, Prone to Burnout", 1.5,
          g(110, 110, 85, 100, 90, 100, 115, 95, 105, 90, 105), 125, 10, 120, 140, 125, -200);
        t("INFP", "Mediator", "Fi Ne Si Te",
          "Gentle and idealistic, guided by private values. Feels others' pain, daydreams through dull work, and is harder on themselves than anyone else is.",
          "Empathetic, Generous, Open-Minded, Creative, Passionate, Idealistic",
          "Unrealistic, Self-Isolating, Unfocused, Emotionally Vulnerable, Too Eager to Please, Self-Critical", 4.4,
          g(105, 115, 75, 95, 85, 90, 120, 100, 95, 100, 115), 120, -10, 70, 130, 130, -300);
        t("ENFJ", "Protagonist", "Fe Ni Se Ti",
          "Warm organiser who pulls people together and speaks up for the weak. Takes on everyone's troubles and can push their idea of what is good for others.",
          "Receptive, Reliable, Passionate, Altruistic, Charismatic",
          "Unrealistic, Overly Idealistic, Condescending, Intense, Overly Empathetic", 2.5,
          g(110, 105, 85, 105, 95, 110, 95, 95, 110, 135, 95), 110, 10, 115, 140, 130, 0);
        t("ENFP", "Campaigner", "Ne Fi Te Si",
          "Enthusiastic, warm and curious; finds something to love in every day and every person. Restless, scattered, and drops chores for a better idea.",
          "Curious, Perceptive, Enthusiastic, Excellent Communicators, Easygoing, Good-Natured and Positive",
          "People-Pleasing, Unfocused, Disorganized, Overly Accommodating, Overly Optimistic, Restless", 8.1,
          g(95, 105, 95, 90, 90, 95, 105, 105, 95, 135, 135), 105, -5, 60, 115, 115, -100);
        t("ISTJ", "Logistician", "Si Te Fi Ne",
          "Does what has to be done, the way it has always been done, and picks up others' slack. Keeps the water and the woodpile full; hates surprises.",
          "Honest and Direct, Disciplined, Very Responsible, Calm and Practical, Organized and Effective, Research-Oriented",
          "Stubborn, Insensitive, Always by the Book, Judgmental, Prone to Burnout", 11.6,
          g(125, 110, 95, 120, 115, 115, 110, 105, 115, 70, 60), 110, 15, 160, 110, 90, 100);
        t("ISFJ", "Defender", "Si Fe Ti Ne",
          "Loyal carer who quietly makes sure everyone is fed and warm. Works harder than they are thanked for, swallows their feelings, and resists change.",
          "Supportive, Reliable, Observant, Enthusiastic, Hardworking, Good Practical Skills",
          "Overly Humble, Taking Things Personally, Repressing Their Feelings, Reluctant to Change, Too Altruistic", 13.8,
          g(125, 115, 80, 115, 105, 105, 110, 100, 105, 95, 65), 115, 15, 140, 140, 120, -200);
        t("ESTJ", "Executive", "Te Si Ne Fi",
          "Organises the camp: who works where, what gets built next. Dedicated and blunt, finds it hard to stop working, and cares about their standing.",
          "Dedicated, Strong-willed, Direct and Honest, Loyal/Patient/Reliable, Enjoy Creating Order, Excellent Organizers",
          "Inflexible and Stubborn, Uncomfortable with Change, Judgmental, Too Focused on Social Status, Difficulty Relaxing, Difficulty Expressing Emotion", 8.7,
          g(115, 100, 100, 125, 110, 130, 100, 100, 120, 105, 70), 100, 25, 150, 100, 90, 400);
        t("ESFJ", "Consul", "Fe Si Ne Ti",
          "The camp's host: remembers everyone, keeps the peace, feels a duty to help. Needs to be needed and is stung by criticism.",
          "Strong Practical Skills, Strong Sense of Duty, Very Loyal, Sensitive and Warm, Good at Connecting with Others",
          "Worried about Their Social Status, Inflexible, Vulnerable to Criticism, Often Too Needy, Too Selfless", 12.3,
          g(120, 110, 85, 115, 100, 105, 95, 95, 105, 135, 70), 110, 10, 130, 135, 125, 0);
        t("ISTP", "Virtuoso", "Ti Se Ni Fe",
          "Cool, practical tinkerer: happiest with a tool in hand or a trail to follow. Private, blunt, quickly bored, and steady when things go wrong.",
          "Diligent and Observant, Handy and Resourceful, Spontaneous, Direct and Authentic, Independent, Grounded",
          "Unapologetic, Insensitive, Private and Reserved, Easily Bored, Overly Skeptical", 5.4,
          g(90, 95, 130, 85, 110, 95, 135, 120, 105, 70, 125), 90, 0, 80, 90, 85, 200);
        t("ISFP", "Adventurer", "Fi Se Ni Te",
          "Gentle free spirit who lives in the moment and notices beauty. Kind and unpredictable; hates rigid plans and is easily upset.",
          "Charming, Sensitive to Others, Kind and Encouraging, Imaginative, Passionate",
          "Difficulty with Structure, Unpredictable, Easily Stressed, Difficulty with Technical Problem-Solving, Fluctuating Self-Esteem", 8.8,
          g(95, 115, 95, 95, 90, 90, 120, 110, 95, 95, 130), 120, -10, 70, 115, 115, -200);
        t("ESTP", "Entrepreneur", "Se Ti Fe Ni",
          "Bold and action-first: jumps at the hunt, the risk, the bargain. Sharp in the moment, impatient with talk, and misses where things are heading.",
          "Bold, Rational and Practical, Original, Perceptive, Direct, Sociable",
          "Insensitive, Impatient, Impulsive, Unstructured, May Miss the Bigger Picture, Defiant", 4.3,
          g(90, 95, 145, 85, 105, 100, 100, 110, 110, 115, 130), 85, 5, 60, 90, 85, 500);
        t("ESFP", "Entertainer", "Se Fi Te Ni",
          "Life of the fire circle: warm, funny and in the moment. Hates conflict and boredom, lives for today and forgets to store for tomorrow.",
          "Bold, Original, Positive and Enthusiastic, Hands-on and Observant, Excellent People Skills",
          "Sensitive, Conflict-Averse, Easily Bored, Poor Long-Term Planners, Unfocused", 8.5,
          g(90, 100, 110, 90, 95, 95, 95, 100, 100, 145, 120), 95, -5, 60, 110, 110, 0);
    }

    // =====================================================================================
    //  THE 32 VARIANTS: how the Assertive and Turbulent sides of each type differ
    // =====================================================================================
    /**
     * One variant: a paraphrase of 16Personalities' "Assertive X vs Turbulent X"
     * article for that type, and the small extra leans it gives on top of the
     * Identity scale's general effect [tune]:
     *   anger     added to aggression        social %  socialise lean (+ = more)
     *   explore % exploring lean             grief %   added to how hard a death hits
     *   store %   added to altruism (working for the store)   novel  extra boredom a routine day
     */
    public record Variant(String code, String note, int anger, int social, int explore, int grief, int store, int novel) {}

    /** VARIANT[type id * 2 + 0] Assertive, [+ 1] Turbulent. */
    public static final Variant[] VARIANT = new Variant[32];

    /** The Assertive or Turbulent variant of type t (the neutral one when personality is off). */
    static Variant variant(Type t, boolean assertive) { return t.id() < 0 ? NEUTRAL_VARIANT : VARIANT[t.id() * 2 + (assertive ? 0 : 1)]; }
    public static final Variant NEUTRAL_VARIANT = new Variant("XXXX", "", 0, 0, 0, 0, 0, 0);

    /** v(code, Assertive note, its effects, Turbulent note, its effects); effects are "key+n" tags. */
    private static void v(String code, String a, String aFx, String t, String tFx) {
        int id = -1;
        for (Type x : ALL) if (x.code().equals(code)) id = x.id();
        VARIANT[id * 2] = fx(code + "-A", a, aFx);
        VARIANT[id * 2 + 1] = fx(code + "-T", t, tFx);
    }
    /**
     * Builds a variant from its tags, "key+n" or "key-n" for anger, social, explore, grief, store and novel.
     */
    private static Variant fx(String code, String note, String tags) {
        int[] k = new int[6];
        String[] names = {"anger", "social", "explore", "grief", "store", "novel"};
        for (String tag : tags.isEmpty() ? new String[0] : tags.split(" ")) {
            int at = Math.max(tag.indexOf('+'), tag.indexOf('-'));
            int i = java.util.Arrays.asList(names).indexOf(tag.substring(0, at));
            if (i < 0) throw new IllegalStateException("bad variant tag " + tag + " in " + code);
            k[i] = Integer.parseInt(tag.substring(at).replace("+", ""));
        }
        return new Variant(code, note, k[0], k[1], k[2], k[3], k[4], k[5]);
    }

    static {
        // Paraphrased from the 16 articles (November 2026); INFJ's [src~] from memory of the article (not reread).
        v("INTJ", "Acts from inner certainty in their own reasoning; shrugs off others' opinions and is a little bolder.", "explore+10",
                  "Driven by wanting to get it right and be seen to; second-guesses plans and craves order.", "store+5");
        v("INTP", "Keeps to a line of thought without needing anyone's nod; can drift away from people.", "social-10",
                  "Swayed by others' approval: freezes waiting for it, or drops a good idea; changes goals often.", "novel+1");
        v("ENTJ", "Stress sharpens them; confident and hard to discourage.", "",
                  "Upsets stick and cloud their thinking; anxious about having upset others, and openly affectionate.", "social+10 anger-200");
        v("ENTP", "Hard to provoke and untroubled by failure, even when outdone.", "",
                  "Seeks approval, reacts to criticism, blames themselves or others for failures.", "anger+200");
        v("INFJ", "Resilient and sure of their values; less worn down by others' troubles.", "",
                  "Perfectionist and prone to burning out; carries others' pain and doubts themselves.", "grief+10 store+5");
        v("INFP", "Hopeful and encouraging; may overlook problems that need attention.", "",
                  "Feels the lows far more, is hard on themselves, and listens more closely to others.", "grief+15 social+5");
        v("ENFJ", "Moves boldly and independently, comfortable with strong feelings.", "",
                  "Self-conscious, asks others' advice, deeply moved by others' troubles.", "grief+10 social+10");
        v("ENFP", "Sees themselves kindly and shakes off mistakes.", "explore+10",
                  "Clings to mistakes (and so spots problems others miss); looks for approval.", "social+10");
        v("ISTJ", "The least impulsive of all; settled, private about feelings.", "novel-1",
                  "Unexpected change rattles them most, yet they push themselves to adapt; more openly emotional.", "anger+150");
        v("ISFJ", "Lets go of what they cannot control and looks for the silver lining.", "",
                  "Anticipates problems early and blames themselves when things go wrong.", "store+10");
        v("ESTJ", "Purposeful and easygoing about feelings; quick to forgive.", "anger-150",
                  "Defensive and more easily angered; feels pressure to conform and needs people more.", "anger+300 social+10");
        v("ESFJ", "Wants hurt over quickly, even grief; regrets drive them on.", "grief-10",
                  "Ruminates over regrets, slow to forgive, needs people and stays loyal too long.", "grief+15 social+10");
        v("ISTP", "Sure of the best way to do a thing; anger fades fast; rarely compares themselves.", "anger-150 explore+10",
                  "Picks up new hobbies often, doubts themselves after a mistake, overwhelmed when things go wrong.", "novel+1");
        v("ISFP", "More adventurous and at ease in their own life.", "explore+15",
                  "Feels stress sooner, which shows them small problems early; works well with others.", "social+5");
        v("ESTP", "Confident and bold; challenges motivate them; socially relaxed.", "explore+10",
                  "More careful and less bold, which saves them from rash mistakes; small decisions weigh on them.", "explore-10");
        v("ESFP", "Comfortable with themselves; stress slides off.", "",
                  "Expresses hard feelings more, is hurt more easily, and forgives more slowly.", "grief+10 anger+100");
    }

    /** No lean at all (Personality.OFF). */
    public static final Type NEUTRAL = new Type(-1, "XXXX", "Neutral", ANALYST, new String[] {"-", "-", "-", "-"}, GRIP_FI, "", new String[0],
            new String[0], 0, g(100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100), 100, 0, 100, 100, 100, 0);

    /** What the Identity scale does (16Personalities' A vs T articles, all 16 types, paraphrased). */
    public static final String ASSERTIVE_WHAT =
        "Assertive (-A): self-assured and even-tempered; stress rolls off them, they let go of regrets and forgive quickly, "
      + "care less what others think, and are bolder. In the sim: less stress from hard days, faster recovery from grief, "
      + "a little more hunting and exploring, and they keep to their goals.";
    public static final String TURBULENT_WHAT =
        "Turbulent (-T): self-conscious and stress-sensitive; they feel the lows (and highs) harder, ruminate on mistakes, "
      + "want others' approval, and are driven to improve. In the sim: more stress and anxiety, grief that lasts, a "
      + "stronger need for company and for doing well, they push on longer before resting, and they change goals more.";
}
