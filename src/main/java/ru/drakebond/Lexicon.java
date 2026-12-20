package ru.drakebond;

import static ru.drakebond.L10n.tr;

import java.util.Locale;

final class Lexicon {
    static final String[] NAMES={"drakebond.skill.claws","drakebond.skill.scales","drakebond.skill.heart","drakebond.skill.wings","drakebond.skill.healing","drakebond.skill.instinct",
        "drakebond.skill.harvest","drakebond.skill.guard","drakebond.skill.charge","drakebond.skill.tailwind","drakebond.skill.storm","drakebond.skill.haven"};
    static final String[] DESC={
        "drakebond.skill_info.claws",
        "drakebond.skill_info.scales",
        "drakebond.skill_info.heart",
        "drakebond.skill_info.wings",
        "drakebond.skill_info.healing",
        "drakebond.skill_info.instinct",
        "drakebond.skill_info.harvest",
        "drakebond.skill_info.guard",
        "drakebond.skill_info.charge",
        "drakebond.skill_info.tailwind",
        "drakebond.skill_info.storm",
        "drakebond.skill_info.haven"
    };
    static final String[] SUMMARY={"drakebond.stat.damage","drakebond.stat.armor","drakebond.stat.health","drakebond.stat.flight","drakebond.stat.regen","drakebond.stat.crit"};
    static final int[] TINT={0xffff9a73,0xff87d3ff,0xffff899f,0xff65e3cf,0xffa4ee98,0xfff8cf78,
        0xffff857a,0xff9eb6ff,0xffffbe60,0xff79e6ff,0xffdea1fc,0xff8de8b9};
    static String num(double x){
        if(Math.abs(x-Math.rint(x))<.001)return Long.toString(Math.round(x));
        return String.format(Locale.ROOT,"%.1f",x).replace('.',tr("drakebond.decimal").charAt(0));
    }
    static String points(int n){
        String form = n % 100 >= 11 && n % 100 <= 14 ? "many" : switch(n % 10) {
            case 1 -> n == 1 ? "one" : "ending_one";
            case 2,3,4 -> "few";
            default -> "many";
        };
        return tr("drakebond.points." + form, n);
    }
    static String value(int i,int[] r){
        double x=Rules.boost(i,r);
        return switch(i){
            case 3->"+"+Math.round(x*100)+"%";
            case 4->num(x)+tr("drakebond.unit.hp");
            case 5->num(x)+"%";
            default->"+"+num(x);
        };
    }
    static String rank(int level){
        return level==50?tr("drakebond.title.legend"):level>=40?tr("drakebond.title.ancient"):level>=25?tr("drakebond.title.sky"):level>=10?tr("drakebond.title.keeper"):tr("drakebond.title.companion");
    }
    private Lexicon(){}
}
