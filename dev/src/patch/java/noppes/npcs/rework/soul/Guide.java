package noppes.npcs.rework.soul;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;

/** M30: the book whoever sets up the camp gets: what to say and what should happen then. */
final class Guide {
    private Guide() { }
    private static final String[] SL = {
        "§lČrna armada§r\n\nPoveljnik Norman in njegovi možje.\n\nGovoriš mu z glasom ali v klepet. Začni z imenom:\n§5Norman, ...§r\nPotem nekaj časa ve, da govoriš njemu.",
        "§l1. Pusti ga pri miru§r\n\nSprehaja se, pregleduje može, vadi na lutki, brusi orožje, sede k ognju. Čez nekaj minut lahko tudi sam začne pogovor.\n\n§8Traja: opazuj ga 3 minute.",
        "§l2. Pogovor§r\n\n§5Norman, kdo si?§r\n§5Kaj se je zgodilo s Severnim kraljestvom?§r\n§5Zapomni si, da se je grad imenoval ...§r\n\nKar mu poveš o preteklosti, si zapomni.",
        "§l3. Četa§r\n\n§5Norman, pojdi po četo in pridi nazaj.§r\n§5Postroji jih pred mano.§r\n§5Sledite mi.§r\n§5Počakajte tukaj.§r\n§5Razpusti četo.§r",
        "§l4. Boj§r\n\nV klepet napiši:\n§1/soul stage foes 15§r\n\nPotem:\n§5Norman, uporniki so blizu. Napadi jih.§r\n\nPelje četo tja, jo zbere in jurišajo.",
        "§l5. Sužnji§r\n\n§5Norman, pokliči osem sužnjev.§r\n§5Naj postavijo lesen stražni stolp tukaj.§r\n§5Material naj bo zastonj.§r\n\nNajprej vidiš bledo skico, potem zidajo.",
        "§l6. Vojska§r\n\n§5Norman, zberi mi vojsko: 40 črnih vitezov.§r\n§5Pošlji jih na ta hrib.§r\n§5Postavi straže na stolp.§r\n\nVojska je večja od čete in jo vidiš tudi na karti.",
        "§lUkazi§r\n\n§1/soul stage§r tabor\n§1/soul stage foes 15§r uporniki\n§1/soul stage clear§r vse pospravi in vrne teren\n§1/soul new norman§r samo Norman\n§1/soul log Norman§r kaj je mislil\n§1/soul list§r vsi značaji"
    };
    static ItemStack book() {
        ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
        NBTTagCompound t = new NBTTagCompound();
        NBTTagList l = new NBTTagList();
        for (String p : SL) { l.appendTag(new NBTTagString(ITextComponent.Serializer.componentToJson(new TextComponentString(p)))); }
        t.setString("title", "Črna armada: navodila");
        t.setString("author", "Norman");
        t.setTag("pages", l);
        t.setBoolean("resolved", true);
        s.setTagCompound(t);
        return s;
    }
}
