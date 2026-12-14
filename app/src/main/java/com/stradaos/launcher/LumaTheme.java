package com.stradaos.launcher;

/** Original LumaOS palettes, based on user supplied @uiuxaadi references. */
final class LumaTheme {
    static final String[] MAKES={"Generic","Škoda","Volkswagen","Audi","BMW","Mercedes-Benz","Porsche","Lamborghini","Tata","Mahindra","Hyundai","Kia","Toyota","Honda","Maruti Suzuki"};
    static final String[] NAMES={"Manufacturer default","Škoda Signature","Midnight Emerald","Blood Moon","Cyber Abyss","Toxic Fallout","Solar Flare","Neon Requiem","Chrome Storm","Crimson Eclipse","Abyssal Teal"};
    // background, surface, secondary surface, strong accent, readable accent, text
    private static final int[][] COLORS={
      {0xff000000,0xff101316,0xff282d32,0xff2e7d5b,0xff5ebe97,0xfff1f4f6},
      {0xff071d16,0xff0e3b2e,0xff174d38,0xff2e7d5b,0xff5ebe97,0xffd6f7e8},
      {0xff240a12,0xff4a1020,0xff7a1f3d,0xffb52d50,0xffe87991,0xfff9d5de},
      {0xff080f24,0xff102b55,0xff164b9a,0xff2879d0,0xff72b9f5,0xffd9eeff},
      {0xff0f1f17,0xff263d20,0xff4b681f,0xff83a82d,0xffc5e66b,0xfff1ffd5},
      {0xff241000,0xff542300,0xff914000,0xffd16a08,0xffffb13b,0xffffe7ae},
      {0xff21091d,0xff50113e,0xff8d1e68,0xffd63b9b,0xfff18bcb,0xfffbe0f1},
      {0xff101316,0xff282d32,0xff505961,0xff858f99,0xffc1cad2,0xfff1f4f6},
      {0xff1c080d,0xff400d18,0xff70152b,0xffa92743,0xffd9687d,0xfff2c5cd},
      {0xff061b20,0xff0a3540,0xff116071,0xff168d9d,0xff65c6ce,0xffd5f4f2}
    };
    private static final int[] DEFAULT={8,1,4,9,4,11-1,9,5,4,9,4,10,9,9,4};
    static int index(int make,int override) {
        if(override>0 && override<NAMES.length) return override;
        return DEFAULT[make>=0 && make<DEFAULT.length?make:0];
    }
    static int[] colors(int make,int override){return COLORS[index(make,override)-1].clone();}
    private LumaTheme(){}
}
