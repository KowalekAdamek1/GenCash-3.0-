package pl.gencash;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.*;
import org.bukkit.NamespacedKey;
import java.io.*;
import java.util.*;

public final class GenCashPlugin extends JavaPlugin implements Listener, CommandExecutor {
    private File dataFile; private YamlConfiguration data; private NamespacedKey upgradeKey, brushKey;
    @Override public void onEnable() {
        saveDefaultConfig(); upgradeKey=new NamespacedKey(this,"upgrade_count"); brushKey=new NamespacedKey(this,"brush_size");
        if(!getDataFolder().exists()) getDataFolder().mkdirs();
        dataFile=new File(getDataFolder(),"data.yml"); data=YamlConfiguration.loadConfiguration(dataFile);
        for(String c:List.of("portfel","autosell","kupmotyke","motyka","drop","farmy","rangi","kit","gencash")) Objects.requireNonNull(getCommand(c)).setExecutor(this);
        getServer().getPluginManager().registerEvents(this,this);
        new BukkitRunnable(){public void run(){for(Player p:Bukkit.getOnlinePlayers()) updateBoard(p);}}.runTaskTimer(this,20L,40L);
    }
    @Override public void onDisable(){saveData();}
    private void saveData(){try{data.save(dataFile);}catch(IOException e){getLogger().warning(e.getMessage());}}
    private String p(Player p,String k){return "players."+p.getUniqueId()+"."+k;}
    private double bal(Player p,String c){return data.getDouble(p(p,c),0);}
    private void set(Player p,String c,double v){data.set(p(p,c),Math.max(0,v));saveData();}
    private boolean pay(Player p,String c,double v){if(p.hasPermission("gencash.admin"))return true;if(bal(p,c)<v)return false;set(p,c,bal(p,c)-v);return true;}
    private void msg(Player p,String s){p.sendMessage(ChatColor.GOLD+"[GenCash] "+ChatColor.GRAY+s);}
    private int upgrades(ItemStack it){if(it==null||!it.hasItemMeta())return 0;return it.getItemMeta().getPersistentDataContainer().getOrDefault(upgradeKey,PersistentDataType.INTEGER,0);}
    private int size(ItemStack it){if(it==null||!it.hasItemMeta())return 0;return it.getItemMeta().getPersistentDataContainer().getOrDefault(brushKey,PersistentDataType.INTEGER,0);}
    private Material tierMaterial(int u){if(u>=65)return Material.NETHERITE_HOE;if(u>=55)return Material.DIAMOND_HOE;if(u>=45)return Material.GOLDEN_HOE;if(u>=25)return Material.IRON_HOE;if(u>=10)return Material.STONE_HOE;return Material.WOODEN_HOE;}
    private String tierName(int u){if(u>=65)return "netherite";if(u>=55)return "diamond";if(u>=45)return "gold";if(u>=25)return "iron";if(u>=10)return "stone";return "wood";}
    private int modelData(int u,int s){String tier=tierName(u);return getConfig().getInt("brush.custom-model-data."+tier+"."+s,0);}
    private ItemStack makeHoe(int s,int u){
        ItemStack it=new ItemStack(tierMaterial(u));ItemMeta m=it.getItemMeta();
        m.setDisplayName(ChatColor.GOLD+"Brush "+s+"x"+s+" "+tierName(u).toUpperCase(Locale.ROOT));
        m.setLore(List.of(ChatColor.GRAY+"Ulepszenia: "+u,ChatColor.GREEN+"Obszar: "+s+"x"+s,ChatColor.YELLOW+"Zbieraj plony i zdobywaj vPLN"));
        m.getPersistentDataContainer().set(brushKey,PersistentDataType.INTEGER,s);
        m.getPersistentDataContainer().set(upgradeKey,PersistentDataType.INTEGER,u);
        int cmd=modelData(u,s); if(cmd>0)m.setCustomModelData(cmd);
        it.setItemMeta(m);return it;
    }
    private double upgradeCost(int next){return Math.ceil(1000.0*Math.pow(getConfig().getDouble("upgrade.growth-factor",1.18),next-1)/50.0)*50.0;}
    private void wallet(Player p){Inventory i=Bukkit.createInventory(null,27,ChatColor.BLACK+"GenCash • Portfel");i.setItem(11,new ItemStack(Material.GOLD_INGOT));i.setItem(13,new ItemStack(Material.AMETHYST_SHARD));i.setItem(15,new ItemStack(Material.NETHERITE_HOE));p.openInventory(i);}
    @Override public boolean onCommand(CommandSender s,Command c,String l,String[] a){
        if(c.getName().equalsIgnoreCase("gencash")){
            if(!s.hasPermission("gencash.admin"))return true;
            if(a.length==1&&a[0].equalsIgnoreCase("reload")){reloadConfig();s.sendMessage("Config przeładowany.");return true;}
            if(a.length==4&&(a[0].equalsIgnoreCase("set")||a[0].equalsIgnoreCase("add"))){Player t=Bukkit.getPlayerExact(a[1]);if(t==null)return true;String cur=a[2].toLowerCase();double n=Double.parseDouble(a[3]);set(t,cur,a[0].equalsIgnoreCase("set")?n:bal(t,cur)+n);return true;}
            return true;
        }
        if(!(s instanceof Player p))return true;
        switch(c.getName().toLowerCase(Locale.ROOT)){
            case "portfel"->wallet(p);
            case "autosell"->{boolean b=!data.getBoolean(p(p,"autosell"));data.set(p(p,"autosell"),b);saveData();msg(p,"AutoSell "+(b?"ON":"OFF"));}
            case "kupmotyke"->{p.getInventory().addItem(makeHoe(3,0));msg(p,"Otrzymano drewnianą Brush 3x3 za 0$.");}
            case "motyka"->{
                ItemStack hand=p.getInventory().getItemInMainHand();int sz=size(hand),u=upgrades(hand);
                if(a.length>0&&a[0].equalsIgnoreCase("ulepsz")){
                    if(sz==0){msg(p,"Trzymaj Brush Motykę.");break;}
                    int next=u+1;double cost=upgradeCost(next);
                    if(!pay(p,"wallet",cost)){msg(p,"Potrzebujesz "+cost+"$ na ulepszenie "+next+".");break;}
                    p.getInventory().setItemInMainHand(makeHoe(sz,next));
                    msg(p,"Ulepszono do poziomu "+next+". Koszt: "+cost+"$.");
                    if(next==10||next==25||next==45||next==55||next==65)msg(p,"Nowy materiał motyki: "+tierMaterial(next).name()+"!");
                } else {
                    msg(p,"Poziom: "+u+" | Rozmiar: "+(sz==0?"brak":sz+"x"+sz)+" | Następne ulepszenie: "+upgradeCost(u+1)+"$");
                    msg(p,"Użyj /motyka ulepsz. Koszt rośnie o 18% za każde ulepszenie.");
                }
            }
            case "drop"->msg(p,"Drop z farm zapisuje vPLN; mnożnik brush zależy od konfiguracji.");
            case "farmy"->msg(p,"Farmy odblokowywane poziomami — konfiguracja do rozbudowy.");
            case "rangi"->msg(p,"VIP 4.99 vPLN | SVIP 14.99 vPLN | MVIP 49.99$ | LEGENDA 99.99$ / 30 dni.");
            case "kit"->msg(p,"Kity rang wymagają aktywnej integracji rang; opisy są w GenCash-opisy.txt.");
        }return true;
    }
    @EventHandler public void click(InventoryClickEvent e){if(e.getView().getTitle().contains("GenCash • Portfel"))e.setCancelled(true);}
    @EventHandler public void breakCrop(BlockBreakEvent e){
        Player p=e.getPlayer();ItemStack tool=p.getInventory().getItemInMainHand();int sz=size(tool);if(sz==0)return;
        Block origin=e.getBlock();if(!crop(origin.getType()))return;e.setCancelled(true);
        int u=upgrades(tool),r=sz/2,count=0;
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            Block b=origin.getRelative(x,0,z);if(!crop(b.getType())||!(b.getBlockData() instanceof Ageable age)||age.getAge()<age.getMaximumAge())continue;
            Material crop=b.getType();Collection<ItemStack> drops=b.getDrops(tool,p);
            if(data.getBoolean(p(p,"autosell"))) {for(ItemStack d:drops)if(d.getType()!=seed(crop))set(p,"wallet",bal(p,"wallet")+d.getAmount()*0.2);}
            else for(ItemStack d:drops)b.getWorld().dropItemNaturally(b.getLocation(),d);
            Location loc=b.getLocation();b.setType(Material.AIR);
            new BukkitRunnable(){public void run(){if(loc.getBlock().getType()==Material.AIR){loc.getBlock().setType(crop);if(loc.getBlock().getBlockData() instanceof Ageable fresh){fresh.setAge(0);loc.getBlock().setBlockData(fresh);}}}}.runTaskLater(this,60L);
            count++;
        }
        double reward=count*getConfig().getDouble("drops.base-vpln-per-crop",0.1)*(1.0+u*0.015);
        if(data.getBoolean(p(p,"totem-active")))reward*=1.5;
        set(p,"vpln",bal(p,"vpln")+reward);data.set(p(p,"mined-vpln"),data.getDouble(p(p,"mined-vpln"))+reward);data.set(p(p,"harvested"),data.getInt(p(p,"harvested"))+count);saveData();
        msg(p,"Zebrano "+count+" roślin • +"+String.format(Locale.US,"%.2f",reward)+" vPLN");
    }
    private boolean crop(Material m){return m==Material.WHEAT||m==Material.CARROTS||m==Material.POTATOES||m==Material.BEETROOTS;}
    private Material seed(Material m){return switch(m){case WHEAT->Material.WHEAT_SEEDS;case BEETROOTS->Material.BEETROOT_SEEDS;case CARROTS->Material.CARROT;case POTATOES->Material.POTATO;default->Material.AIR;};}
    private void updateBoard(Player p){
        Scoreboard b=Bukkit.getScoreboardManager().getNewScoreboard();Objective o=b.registerNewObjective("gencash","dummy",ChatColor.GOLD+"GENCASH");o.setDisplaySlot(DisplaySlot.SIDEBAR);
        o.getScore(ChatColor.GRAY+"Portfel: "+ChatColor.WHITE+String.format(Locale.US,"%.2f",bal(p,"wallet"))+"$").setScore(5);
        o.getScore(ChatColor.LIGHT_PURPLE+"vPLN: "+ChatColor.WHITE+String.format(Locale.US,"%.2f",bal(p,"vpln"))).setScore(4);
        o.getScore(ChatColor.YELLOW+"Wykopane vPLN: "+ChatColor.WHITE+String.format(Locale.US,"%.2f",data.getDouble(p(p,"mined-vpln")))).setScore(3);
        o.getScore(ChatColor.GREEN+"Rośliny: "+ChatColor.WHITE+data.getInt(p(p,"harvested"))).setScore(2);
        o.getScore(ChatColor.DARK_GRAY+"gencash").setScore(1);p.setScoreboard(b);
    }
}
