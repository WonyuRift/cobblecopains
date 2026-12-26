package fr.cobblecopains.client.attack;

/** De quoi une attaque est faite : ses éclats, son nuage, ses couleurs et sa trace au sol. */
enum Look {
    NORMAL(Ink.DUST_CUBE, 0xFFFFFF, Ink.PUFF, 0xFFF0D0, 0xF6EFE2, 0xB9A98A, Ink.CRACK, null),
    WIND(Ink.STEEL_CUBE, 0xDCF6FF, Ink.PUFF, 0xBCE8FF, 0xF0FBFF, 0xCFE6F0, null, null),
    FIRE(Ink.FIRE_CUBE, 0xFFFFFF, Ink.FLAME, 0xFFA030, 0xFFFFFF, 0x4A4440, Ink.SCORCH, Ink.SCORCH_GLOW),
    WATER(Ink.WATER_CUBE, 0xFFFFFF, Ink.PUFF, 0x58B8FF, 0xE2F6FF, 0xC4E4F8, Ink.PUDDLE, null),
    GRASS(Ink.LEAF, 0xFFFFFF, Ink.PUFF, 0xC8F58A, 0xF2FFE0, 0xB9A98A, Ink.CRACK, null),
    PETAL(Ink.PETAL, 0xFFB0DA, Ink.PUFF, 0xFFA0D4, 0xFFE6F4, 0xFFD0E8, null, null),
    DRAGON(Ink.DRAGON_CUBE, 0xFFFFFF, Ink.DRAGON_FLAME, 0x9A6CFF, 0xFFFFFF, 0x4A3A66, Ink.SCORCH, null),
    DARK(Ink.DARK_CUBE, 0xFFFFFF, Ink.PUFF, 0xA060D8, 0x6A4A8C, 0x2E2046, null, null),
    STEEL(Ink.STEEL_CUBE, 0xFFFFFF, Ink.PUFF, 0xDCEBFF, 0xE8F0F6, 0x9AA6B2, null, null),
    ICE(Ink.ICE_CUBE, 0xFFFFFF, Ink.PUFF, 0x90DCFF, 0xE8FAFF, 0xC8E8F6, Ink.FROST, null),
    ROCK(Ink.ROCK_CUBE, 0xFFFFFF, Ink.PUFF, 0xFFD9A0, 0xD8C8A8, 0x9A8A70, Ink.CRACK, null),
    RAGE(Ink.DUST_CUBE, 0xFF6A58, Ink.PUFF, 0xFF4030, 0xFFC4B4, 0x7A4A42, Ink.CRACK, null),
    GHOST(Ink.DRAGON_CUBE, 0xFFFFFF, Ink.GHOST_FLAME, 0x7E70F4, 0xFFFFFF, 0x2A2250, Ink.SCORCH, null),
    STAR(Ink.STAR, 0xFFFFFF, Ink.PUFF, 0xFFE05A, 0xFFF6D0, 0xE8D8A8, null, null),
    MAGIC(Ink.MAGIC_LEAF, 0xF4B8FF, Ink.PUFF, 0xE890FF, 0xFFF0FF, 0xDCCCF0, null, null),
    BUG(Ink.DUST_CUBE, 0xC4EC5A, Ink.PUFF, 0xC8F060, 0xF2FFD0, 0xA8B080, null, null),
    FIGHT(Ink.DUST_CUBE, 0xFFB070, Ink.PUFF, 0xFF9A48, 0xFFEAD0, 0xB09078, Ink.CRACK, null),
    MUD(Ink.MUD_CUBE, 0xFFFFFF, Ink.PUFF, 0xD0A468, 0xC8A070, 0x8A6844, Ink.MUD, null),
    SAND(Ink.DUST_CUBE, 0xFFE9B0, Ink.PUFF, 0xFFE6B0, 0xF0DCB0, 0xD8C090, null, null),
    ELECTRIC(Ink.DUST_CUBE, 0xFFE860, Ink.SPARK, 0xFFE040, 0xB89A28, 0x5A5A48, Ink.SCORCH, null),
    /** L'aura, comme celle de Lucario : un bleu clair. */
    AURA(Ink.DUST_CUBE, 0x9CCBFF, Ink.PUFF, 0x4A90FF, 0xE0F0FF, 0x7088A8, Ink.CRACK, null),
    /** Le poison : un violet sombre, des bulles. */
    POISON(Ink.DUST_CUBE, 0xC890F0, Ink.PUFF, 0xB060E8, 0xD8B0F0, 0x5A3A70, null, null);

    final Ink shard;
    final int shardTint;
    final Ink cloud;
    final int glow;
    final int cloudTint;
    final int smoke;
    /** La trace au sol, ou null. */
    final Ink mark;
    /** Ce qui brille encore sur la trace, ou null. */
    final Ink embers;

    Look(Ink shard, int shardTint, Ink cloud, int glow, int cloudTint, int smoke, Ink mark, Ink embers) {
        this.shard = shard;
        this.shardTint = shardTint;
        this.cloud = cloud;
        this.glow = glow;
        this.cloudTint = cloudTint;
        this.smoke = smoke;
        this.mark = mark;
        this.embers = embers;
    }

    /** Le feu brille dans le noir, le reste reçoit la lumière du monde. */
    boolean shines() {
        return cloud != Ink.PUFF;
    }

    /** Des feuilles, des pétales ou des étoiles, qui tombent doucement. */
    boolean light() {
        return shard == Ink.LEAF || shard == Ink.PETAL || magic();
    }

    /** Des éclats qui brillent, même dans un nuage qui ne brille pas. */
    boolean magic() {
        return shard == Ink.STAR || shard == Ink.MAGIC_LEAF;
    }
}
