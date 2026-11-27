package lat.bastionmc.enchants;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.command.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.Component;
import java.io.File;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.*;

public final class Enchants extends JavaPlugin implements Listener, TabExecutor {
    private final Set<UUID> mining = new HashSet<>(), launching = new HashSet<>();
    private final Map<UUID,Long> cooldowns = new HashMap<>();
    private File cooldownFile;
    private static final List<String> IDS = List.of("saltodevuelo", "3x3", "golpehelado", "decapitador");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacySection();
    private NamespacedKey key(String s){return new NamespacedKey(this,s);}
    private String cfg(String p){return getConfig().getString(p, "");}
    private String color(String s){Matcher m=Pattern.compile("&#([0-9a-fA-F]{6})").matcher(s); StringBuffer b=new StringBuffer(); while(m.find()){StringBuilder x=new StringBuilder("§x"); for(char c:m.group(1).toCharArray())x.append('§').append(c);m.appendReplacement(b,Matcher.quoteReplacement(x.toString()));}m.appendTail(b);return ChatColor.translateAlternateColorCodes('&',b.toString());}
    private Component component(String s){return LEGACY.deserialize(color(s)).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC,false);}
    private void msg(CommandSender p,String k){p.sendMessage(color(cfg("messages.prefix")+cfg("messages."+k)));}
    private int num(ItemStack i,String k,int def){return i==null||!i.hasItemMeta()?def:i.getItemMeta().getPersistentDataContainer().getOrDefault(key(k),PersistentDataType.INTEGER,def);}
    private String str(ItemStack i,String k){return i==null||!i.hasItemMeta()?"":i.getItemMeta().getPersistentDataContainer().getOrDefault(key(k),PersistentDataType.STRING,"");}
    private void put(ItemMeta m,String k,int n){m.getPersistentDataContainer().set(key(k),PersistentDataType.INTEGER,n);}
    private void put(ItemMeta m,String k,String s){m.getPersistentDataContainer().set(key(k),PersistentDataType.STRING,s);}
    private String path(String id){return "enchants."+id+".";}
    private int max(String id){return id.equals("3x3")||id.equals("decapitador")?4:3;}
    private boolean enabled(String id){return getConfig().getBoolean(path(id)+"enabled");}
    private boolean compatible(ItemStack i,String id){return i!=null && switch(id){case "3x3" -> i.getType().name().endsWith("_PICKAXE"); case "saltodevuelo" -> i.getType()==Material.ELYTRA; case "golpehelado", "decapitador" -> i.getType().name().endsWith("_SWORD"); default -> false;};}
    private boolean scrollTarget(ItemStack i){if(i==null||i.getAmount()!=1)return false; String t=i.getType().name();return t.matches(".*_(PICKAXE|AXE|SHOVEL|HOE|SWORD|HELMET|CHESTPLATE|LEGGINGS|BOOTS)")||Set.of("ELYTRA","BOW","CROSSBOW","TRIDENT","MACE","SHIELD","FISHING_ROD","SHEARS").contains(t);}
    private String roman(int n){return List.of("","I","II","III","IV").get(n);}
    private String fmt(String s,String id,int level,double a,double b,double c){String p=path(id), l=p+"levels."+level+".";return s.replace("{enchant}",cfg(p+"name")).replace("{roman}",roman(level)).replace("{description}",cfg(p+"description")).replace("{target}",cfg(p+"target")).replace("{height}",cfg(l+"height")).replace("{cooldown}",cfg(l+"cooldown")).replace("{duration}",cfg(l+"duration")).replace("{damage}",cfg(l+"damage")).replace("{chance}",cfg(l+"chance")).replace("{success}",pct(a)).replace("{failure}",pct(b)).replace("{destroy}",pct(c)).replace("{detail}",fmtDetail(id,level));}
    private String fmtDetail(String id,int n){String p=path(id),l=p+"levels."+n+".";return cfg(p+"detail").replace("{height}",cfg(l+"height")).replace("{cooldown}",cfg(l+"cooldown")).replace("{duration}",cfg(l+"duration")).replace("{damage}",cfg(l+"damage")).replace("{chance}",cfg(l+"chance"));}
    private String pct(double n){return java.math.BigDecimal.valueOf(n).stripTrailingZeros().toPlainString();}
    private double prob(ItemStack i,String k){return i.getItemMeta().getPersistentDataContainer().getOrDefault(key(k),PersistentDataType.DOUBLE,0d);}
    private boolean valid(double a,double b,double c){return Double.isFinite(a)&&Double.isFinite(b)&&Double.isFinite(c)&&a>=0&&b>=0&&c>=0&&Math.abs(a+b+c-100)<0.0000001;}
    private ItemStack material(String path,Material fallback){Material m=Material.matchMaterial(cfg(path));return new ItemStack(m==null||!m.isItem()||m.isAir()?fallback:m);}
    private ItemStack book(String id,int n,double a,double b,double c){ItemStack i=material("book.material",Material.ENCHANTED_BOOK); ItemMeta m=i.getItemMeta();put(m,"kind","book");put(m,"id",id);put(m,"level",n);m.getPersistentDataContainer().set(key("success"),PersistentDataType.DOUBLE,a);m.getPersistentDataContainer().set(key("failure"),PersistentDataType.DOUBLE,b);m.getPersistentDataContainer().set(key("destroy"),PersistentDataType.DOUBLE,c);m.setEnchantmentGlintOverride(getConfig().getBoolean("book.glow",true));m.displayName(component(fmt(cfg("book.name"),id,n,a,b,c)));m.lore(getConfig().getStringList("book.lore").stream().map(s->component(fmt(s,id,n,a,b,c))).toList());i.setItemMeta(m);return i;}
    private ItemStack scroll(){ItemStack i=material("scroll.material",Material.PAPER);ItemMeta m=i.getItemMeta();put(m,"kind","scroll");m.displayName(component(cfg("scroll.name")));m.lore(getConfig().getStringList("scroll.lore").stream().map(this::component).toList());m.setEnchantmentGlintOverride(getConfig().getBoolean("scroll.glow"));i.setItemMeta(m);return i;}
    // Store our own lore lines so upgrades do not overwrite lore belonging to other plugins.
    private void refresh(ItemStack i,ItemMeta m){List<Component> lore=m.lore()==null?new ArrayList<>():new ArrayList<>(m.lore());String old=m.getPersistentDataContainer().getOrDefault(key("own_lore"),PersistentDataType.STRING,"");if(!old.isEmpty())for(String line:old.split("\n",-1)){int pos=lore.lastIndexOf(component(line));if(pos>=0)lore.remove(pos);}List<String> lines=new ArrayList<>();for(String id:IDS){int n=m.getPersistentDataContainer().getOrDefault(key("enchant_"+id),PersistentDataType.INTEGER,0);if(n>0&&n<=max(id))lines.add(fmt(cfg(path(id)+"applied-lore"),id,n,0,0,0));}if(m.getPersistentDataContainer().has(key("shield"),PersistentDataType.INTEGER))lines.add(cfg("scroll.applied-lore"));lore.addAll(0,lines.stream().map(this::component).toList());put(m,"own_lore",String.join("\n",lines));m.lore(lore);i.setItemMeta(m);}
    @Override public void onEnable(){saveDefaultConfig();mergeNewDefaults();getServer().getScheduler().runTaskTimer(this,this::tickFrost,1,1);cooldownFile=new File(getDataFolder(),"cooldowns.yml");YamlConfiguration y=YamlConfiguration.loadConfiguration(cooldownFile);for(String k:y.getKeys(false))try{long t=y.getLong(k);if(t>System.currentTimeMillis())cooldowns.put(UUID.fromString(k),t);}catch(IllegalArgumentException ignored){}getServer().getPluginManager().registerEvents(this,this);Objects.requireNonNull(getCommand("enchants")).setExecutor(this);getCommand("enchants").setTabCompleter(this);getServer().getScheduler().runTaskTimer(this,()->{long now=System.currentTimeMillis();Iterator<Map.Entry<UUID,Long>> it=cooldowns.entrySet().iterator();while(it.hasNext()){var e=it.next();if(e.getValue()>now)continue;Player p=Bukkit.getPlayer(e.getKey());if(p!=null&&getConfig().getBoolean(path("saltodevuelo")+"ready-notice"))p.sendActionBar(component(cfg("messages.ready")));it.remove();}},20,20);}
    private void saveCooldowns(){YamlConfiguration y=new YamlConfiguration();cooldowns.forEach((id,t)->y.set(id.toString(),t));try{y.save(cooldownFile);}catch(Exception ex){getLogger().warning("No se pudo guardar cooldowns: "+ex.getMessage());}}
    @Override public void onDisable(){frost.values().forEach(f->clearFrostBar(f.target));frost.clear();saveCooldowns();}
    @EventHandler public void hide(PlayerCommandSendEvent e){if(!e.getPlayer().isOp())e.getCommands().removeIf(s->s.equalsIgnoreCase("enchants")||s.equalsIgnoreCase("bastionmcenchants:enchants"));}
    private void consume(InventoryClickEvent e,ItemStack cursor){ItemStack next=cursor.clone();next.setAmount(cursor.getAmount()-1);e.getView().setCursor(next.getAmount()==0?null:next);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void apply(InventoryClickEvent e){if(!(e.getWhoClicked() instanceof Player p)||e.getClickedInventory()!=p.getInventory()||e.getView().getType()!=InventoryType.CRAFTING||!(e.getClick()==ClickType.LEFT||e.getClick()==ClickType.RIGHT))return;ItemStack cursor=e.getCursor(),i=e.getCurrentItem();String kind=str(cursor,"kind");if(!kind.equals("book")&&!kind.equals("scroll"))return;if(i==null||i.getType().isAir())return;e.setCancelled(true);if(i.getAmount()!=1){msg(p,"incompatible");return;}i=i.clone();ItemMeta m=i.getItemMeta();if(kind.equals("scroll")){if(!scrollTarget(i)){msg(p,"incompatible");return;}if(num(i,"shield",0)>0){msg(p,"already-protected");return;}put(m,"shield",1);refresh(i,m);e.setCurrentItem(i);consume(e,cursor);msg(p,"protected");return;}String id=str(cursor,"id");int n=num(cursor,"level",0);if(!IDS.contains(id)||!enabled(id)||n<1||n>max(id)||!compatible(i,id)){msg(p,"incompatible");return;}if(num(i,"enchant_"+id,0)>=n){msg(p,"existing");return;}double a=prob(cursor,"success"),b=prob(cursor,"failure"),c=prob(cursor,"destroy");if(!valid(a,b,c)){msg(p,"invalid");return;}double r=ThreadLocalRandom.current().nextDouble(100);consume(e,cursor);if(r<a){put(m,"enchant_"+id,n);refresh(i,m);e.setCurrentItem(i);msg(p,"success");}else if(r<a+b){msg(p,"failure");}else if(num(i,"shield",0)>0){m.getPersistentDataContainer().remove(key("shield"));refresh(i,m);e.setCurrentItem(i);msg(p,"saved-by-scroll");}else{e.setCurrentItem(null);msg(p,"destruction");}}
    private boolean worldAllowed(Player p,String id){return !getConfig().getStringList(path(id)+"blocked-worlds").contains(p.getWorld().getName());}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void mine(BlockBreakEvent e){Player p=e.getPlayer();UUID u=p.getUniqueId();if(mining.contains(u)||!enabled("3x3")||!worldAllowed(p,"3x3")||p.getGameMode()!=GameMode.SURVIVAL)return;ItemStack tool=p.getInventory().getItemInMainHand();int n=num(tool,"enchant_3x3",0);if(!compatible(tool,"3x3")||n<1||n>4||ThreadLocalRandom.current().nextDouble(100)>=getConfig().getDouble(path("3x3")+"levels."+n+".chance"))return;Block center=e.getBlock();if(!minable(center,tool))return;// Intersect the actual broken block, not a different block selected by a second world ray trace.
        Location eye=p.getEyeLocation(); Vector look=eye.getDirection();
        org.bukkit.util.BoundingBox bounds=new org.bukkit.util.BoundingBox(center.getX(),center.getY(),center.getZ(),center.getX()+1,center.getY()+1,center.getZ()+1);
        org.bukkit.util.RayTraceResult hit=bounds.rayTrace(eye.toVector(),look,10.0);
        BlockFace face=hit==null?null:hit.getHitBlockFace();
        double x=Math.abs(look.getX()),y=Math.abs(look.getY()),z=Math.abs(look.getZ());
        int axis=y>=x&&y>=z?1:x>=z?0:2;
        if(face!=null){if(face.getModY()!=0)axis=1;else if(face.getModX()!=0)axis=0;else if(face.getModZ()!=0)axis=2;}
        final int plane=axis;
        // Mine inward from the struck face, never behind the exposed surface.
        final int inward=face!=null && (plane==0?face.getModX():plane==1?face.getModY():face.getModZ())!=0
                ? -(plane==0?face.getModX():plane==1?face.getModY():face.getModZ())
                : (plane==0?look.getX():plane==1?look.getY():look.getZ())>=0?1:-1;
        if(getConfig().getBoolean(path("3x3")+"debug",false))getLogger().info("3x3 centro="+center.getX()+","+center.getY()+","+center.getZ()+" cara="+face+" plano="+plane);
        final int slot=p.getInventory().getHeldItemSlot();
        final Material toolType=tool.getType();
        Bukkit.getScheduler().runTask(this,()->{
            if(!p.isOnline()||p.isDead()||!p.getWorld().equals(center.getWorld())||p.getLocation().distanceSquared(center.getLocation())>100||p.getInventory().getHeldItemSlot()!=slot||!center.isEmpty())return;
            mining.add(u);
            int broken=0, skipped=0, rejected=0;
            List<Block> area = new ArrayList<>();
            area.add(center);
            boolean debug=getConfig().getBoolean(path("3x3")+"debug",false);
            try {
                layers: for(int depth=0;depth<3;depth++) for(int a=-1;a<=1;a++) for(int b=-1;b<=1;b++) {
                    if(depth==0&&a==0&&b==0)continue;
                    ItemStack current=p.getInventory().getItemInMainHand();
                    // Other plugins may update item statistics and lore on each break.
                    // Check the held slot, material and enchantment, not mutable metadata.
                    if(p.getInventory().getHeldItemSlot()!=slot||current.getType()!=toolType||num(current,"enchant_3x3",0)!=n)break layers;
                    int d=depth*inward;
                    Block block=plane==0?center.getRelative(d,a,b):plane==1?center.getRelative(a,d,b):center.getRelative(a,b,d);
                    if(block.getY()<block.getWorld().getMinHeight()||block.getY()>=block.getWorld().getMaxHeight()||!block.getWorld().isChunkLoaded(block.getX()>>4,block.getZ()>>4)){skipped++;continue;}
                    area.add(block);
                    Material before=block.getType();
                    if(!minable(block,current)){skipped++;if(debug)getLogger().info("3x3 omitido: "+block.getLocation()+" "+before);continue;}
                    boolean result=p.breakBlock(block);
                    if(result && block.getType()!=before){broken++;}else{rejected++;}
                    if(debug)getLogger().info("3x3 bloque "+block.getX()+","+block.getY()+","+block.getZ()+" antes="+before+" despues="+block.getType()+" retorno="+result);
                }
            } finally {
                mining.remove(u);
                // Resend authoritative block states, never fake air or bypass break events.
                Bukkit.getScheduler().runTask(this,()->{
                    if(!p.isOnline()||!p.getWorld().equals(center.getWorld()))return;
                    for(Block block:area) if(block.getWorld().isChunkLoaded(block.getX()>>4,block.getZ()>>4)) {
                        p.sendBlockChange(block.getLocation(),block.getBlockData());
                        if(debug)getLogger().info("3x3 verificacion "+block.getX()+","+block.getY()+","+block.getZ()+" estado="+block.getType());
                    }
                });
                if(debug)getLogger().info("3x3 "+p.getName()+" plano="+plane+" profundidad=3 direccion="+inward+" adicionales rotos="+broken+" omitidos="+skipped+" rechazados="+rejected);
            }
        });
    }
    private boolean minable(Block b,ItemStack tool){return !b.isEmpty()&&!b.isLiquid()&&!(b.getState() instanceof org.bukkit.block.TileState)&&!getConfig().getStringList(path("3x3")+"blocked-materials").contains(b.getType().name())&&b.getType().getHardness()>=0&&Tag.MINEABLE_PICKAXE.isTagged(b.getType())&&b.isPreferredTool(tool);}
    private boolean wings(Player p){ItemStack i=p.getInventory().getChestplate();return i!=null&&i.getType()==Material.ELYTRA&&num(i,"enchant_saltodevuelo",0)>0&&(!(i.getItemMeta() instanceof Damageable d)||d.getDamage()<i.getType().getMaxDurability()-1);}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true) public void jump(PlayerJumpEvent e){Player p=e.getPlayer();UUID id=p.getUniqueId();if(!p.isSneaking()||!wings(p)||!enabled("saltodevuelo")||p.isFlying()||p.isGliding()||p.isInsideVehicle()||p.isInWater()||p.getGameMode()!=GameMode.SURVIVAL||launching.contains(id))return;if(!worldAllowed(p,"saltodevuelo")||!regionAllowed(p,p.getLocation())){msg(p,"blocked");return;}long now=System.currentTimeMillis(),until=cooldowns.getOrDefault(id,0L);if(until>now){if(getConfig().getBoolean(path("saltodevuelo")+"actionbar")){long s=(until-now+999)/1000;p.sendActionBar(component(cfg("messages.cooldown").replace("{time}",String.format("%02d:%02d",s/60,s%60))));}return;}int n=num(p.getInventory().getChestplate(),"enchant_saltodevuelo",0);if(n>3)return;var glideCheck=new org.bukkit.event.entity.EntityToggleGlideEvent(p,true);Bukkit.getPluginManager().callEvent(glideCheck);if(glideCheck.isCancelled()){msg(p,"blocked");return;}String l=path("saltodevuelo")+"levels."+n+".";double height=Math.max(1,Math.min(64,getConfig().getDouble(l+"height")));long seconds=Math.max(0,getConfig().getLong(l+"cooldown"));double goal=e.getFrom().getY()+height;World world=p.getWorld();Location start=p.getLocation();cooldowns.put(id,now+seconds*1000);saveCooldowns();launching.add(id);try{p.playSound(p.getLocation(),Sound.valueOf(cfg(path("saltodevuelo")+"sound")),1,1);}catch(Exception ignored){}p.setVelocity(new Vector(0,0.8,0));new BukkitRunnable(){int ticks=0;void stop(){launching.remove(id);cancel();}public void run(){if(!launching.contains(id)||!p.isOnline()||p.isDead()||!p.getWorld().equals(world)||!wings(p)||p.isInsideVehicle()||p.isFlying()||ticks++>100||p.getLocation().distanceSquared(start)>Math.pow(height+8,2)){stop();return;}Location at=p.getLocation();double remaining=goal-at.getY();if(remaining<=0.15){p.setVelocity(new Vector(0,0,0));p.setGliding(true);stop();return;}double step=Math.min(0.85,remaining);Location next=at.clone().add(0,step+0.15,0);if(!regionAllowed(p,next)||!clearAbove(p,step)){p.setVelocity(new Vector(0,0,0));stop();return;}p.setFallDistance(0);p.setVelocity(new Vector(0,step,0));try{world.spawnParticle(Particle.valueOf(cfg(path("saltodevuelo")+"particle")),at,3,0.15,0.1,0.15,0);}catch(Exception ignored){}}}.runTaskTimer(this,1,1);}
    private boolean clearAbove(Player p,double step){var box=p.getBoundingBox();World w=p.getWorld();for(int x=(int)Math.floor(box.getMinX()+0.01);x<=Math.floor(box.getMaxX()-0.01);x++)for(int z=(int)Math.floor(box.getMinZ()+0.01);z<=Math.floor(box.getMaxZ()-0.01);z++)for(int y=(int)Math.floor(box.getMaxY()-0.01);y<=Math.floor(box.getMaxY()+step+0.05);y++)if(y>=w.getMaxHeight()||!w.getBlockAt(x,y,z).isPassable())return false;return true;}
    // Optional WorldGuard integration via reflection; no hard dependency.
    private boolean regionAllowed(Player p,Location at){if(!Bukkit.getPluginManager().isPluginEnabled("WorldGuard"))return true;try{Class<?> wg=Class.forName("com.sk89q.worldguard.WorldGuard"),adapter=Class.forName("com.sk89q.worldedit.bukkit.BukkitAdapter"),weLoc=Class.forName("com.sk89q.worldedit.util.Location"),rp=Class.forName("com.sk89q.worldguard.protection.association.RegionAssociable"),flag=Class.forName("com.sk89q.worldguard.protection.flags.StateFlag");Object instance=wg.getMethod("getInstance").invoke(null),platform=wg.getMethod("getPlatform").invoke(instance),container=platform.getClass().getMethod("getRegionContainer").invoke(platform),query=container.getClass().getMethod("createQuery").invoke(container),loc=adapter.getMethod("adapt",Location.class).invoke(null,at);Object regions=query.getClass().getMethod("getApplicableRegions",weLoc).invoke(query,loc);for(Object region:(Iterable<?>)regions){String name=(String)region.getClass().getMethod("getId").invoke(region);if(getConfig().getStringList(path("saltodevuelo")+"blocked-regions").contains(name))return false;}Object registry=wg.getMethod("getFlagRegistry").invoke(instance);Object glide=registry.getClass().getMethod("get",String.class).invoke(registry,"glide");if(glide==null||!flag.isInstance(glide))return true;Class<?> plugin=Class.forName("com.sk89q.worldguard.bukkit.WorldGuardPlugin");Object local=plugin.getMethod("wrapPlayer",Player.class).invoke(plugin.getMethod("inst").invoke(null),p);Object arr=java.lang.reflect.Array.newInstance(flag,1);java.lang.reflect.Array.set(arr,0,glide);Object state=query.getClass().getMethod("queryState",weLoc,rp,arr.getClass()).invoke(query,loc,local,arr);return state==null||!state.toString().equals("DENY");}catch(Exception ex){return false;}}
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true) public void teleport(PlayerTeleportEvent e){launching.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void quit(PlayerQuitEvent e){launching.remove(e.getPlayer().getUniqueId());frost.remove(e.getPlayer().getUniqueId());frost.values().removeIf(f->f.attacker.equals(e.getPlayer().getUniqueId()));}

    // Merge only missing keys, never overwrite existing settings or item data.
    private void mergeNewDefaults(){
        var c=getConfig(); var defaults=c.getDefaults();
        if(defaults==null)return;
        boolean changed=false;
        for(String k:defaults.getKeys(true)){
            if(defaults.isConfigurationSection(k))continue;
            if(!c.contains(k,true)){c.set(k,defaults.get(k));changed=true;}
        }
        if(changed)saveConfig();
    }
    private static final class Frost {
        final LivingEntity target; UUID attacker; int level; long end,next;
        Frost(LivingEntity target, UUID attacker,int level,long end,long next){this.target=target;this.attacker=attacker;this.level=level;this.end=end;this.next=next;}
    }
    private final Map<UUID,Frost> frost=new HashMap<>();
    private long frostClock=0;
    private final Set<UUID> frostDamage=new HashSet<>();
    private void clearFrostBar(LivingEntity target){if(target instanceof Player p && p.isOnline() && getConfig().getBoolean(path("golpehelado")+"victim-actionbar",true))p.sendActionBar(Component.empty());}
    private String combatText(String text,Player attacker,LivingEntity victim,int level,long seconds){
        return text.replace("{attacker}",attacker.getName()).replace("{victim}",victim.getName()).replace("{roman}",roman(level)).replace("{time}",Long.toString(seconds));
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void frostHit(EntityDamageByEntityEvent e){
        if(frostDamage.contains(e.getEntity().getUniqueId())||e.getDamageSource().getDamageType()==DamageType.FREEZE||!(e.getDamager() instanceof Player p)||!(e.getEntity() instanceof LivingEntity victim)||e.getFinalDamage()<=0||e.getCause()!=org.bukkit.event.entity.EntityDamageEvent.DamageCause.ENTITY_ATTACK||!enabled("golpehelado")||!worldAllowed(p,"golpehelado"))return;
        ItemStack sword=p.getInventory().getItemInMainHand();int level=num(sword,"enchant_golpehelado",0);
        if(level<1||level>3||!compatible(sword,"golpehelado"))return;
        String base=path("golpehelado"); long duration=Math.max(1,Math.min(120,getConfig().getLong(base+"levels."+level+".duration",level*4)))*20;
        UUID id=victim.getUniqueId();Frost previous=frost.get(id);long end=frostClock+duration;
        if(previous==null){frost.put(id,new Frost(victim,p.getUniqueId(),level,end,frostClock+20));}
        else if(end>=previous.end){previous.end=end;previous.level=level;previous.attacker=p.getUniqueId();}
        if(getConfig().getBoolean(base+"attacker-actionbar",true))p.sendActionBar(component(combatText(cfg(base+"attacker-message"),p,victim,level,duration/20)));
    }
    private void tickFrost(){
        frostClock++;
        for(Frost f:new ArrayList<>(frost.values())){
            LivingEntity target=f.target;UUID id=target.getUniqueId();
            Player attacker=Bukkit.getPlayer(f.attacker);String base=path("golpehelado");
            if(frostClock>=f.end||!enabled("golpehelado")||!target.isValid()||target.isDead()||attacker==null||!attacker.isOnline()||!attacker.getWorld().equals(target.getWorld())||!worldAllowed(attacker,"golpehelado")||getConfig().getStringList(base+"blocked-worlds").contains(target.getWorld().getName())){frost.remove(id,f);clearFrostBar(target);continue;}
            if(frostClock%5==0){
                try{target.getWorld().spawnParticle(Particle.valueOf(cfg(base+"particle")),target.getLocation().add(0,target.getHeight()/2,0),Math.max(0,Math.min(30,getConfig().getInt(base+"particle-count",5))),0.35,0.5,0.35,0.01);}catch(IllegalArgumentException ignored){}
                if(target instanceof Player victim&&getConfig().getBoolean(base+"victim-actionbar",true))victim.sendActionBar(component(combatText(cfg(base+"victim-message"),attacker,target,f.level,(f.end-frostClock+19)/20)));
            }
            if(frostClock>=f.next){
                f.next=frostClock+20;
                double damage=getConfig().getDouble(base+"levels."+f.level+".damage",1.0);
                if(Double.isFinite(damage)&&damage>0){
                    // Native FREEZE damage with player attribution; no freeze ticks, slowness or manual health changes.
                    frostDamage.add(id);
                    try {target.damage(Math.min(100,damage),DamageSource.builder(DamageType.FREEZE).withCausingEntity(attacker).withDirectEntity(attacker).build());}
                    finally {frostDamage.remove(id);}
                }
            }
        }
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void clearFrostOnDeath(EntityDeathEvent e){if(frost.remove(e.getEntity().getUniqueId())!=null)clearFrostBar(e.getEntity());}
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void decapitate(PlayerDeathEvent e){
        Player victim=e.getEntity();
        if(!enabled("decapitador")||!(e.getDamageSource().getDirectEntity() instanceof Player killer)||killer.equals(victim)||!worldAllowed(killer,"decapitador"))return;
        if(e.getDamageSource().getDamageType()!=DamageType.PLAYER_ATTACK)return;
        ItemStack sword=killer.getInventory().getItemInMainHand();int level=num(sword,"enchant_decapitador",0);
        if(level<1||level>4||!compatible(sword,"decapitador"))return;
        String base=path("decapitador");double chance=getConfig().getDouble(base+"levels."+level+".chance",level*25.0);
        if(!Double.isFinite(chance)||ThreadLocalRandom.current().nextDouble(100)>=chance)return;
        ItemStack head=new ItemStack(Material.PLAYER_HEAD);SkullMeta meta=(SkullMeta)head.getItemMeta();
        meta.setPlayerProfile(victim.getPlayerProfile());
        meta.displayName(component(combatText(cfg(base+"head-name"),killer,victim,level,0)));
        meta.lore(getConfig().getStringList(base+"head-lore").stream().map(line->component(combatText(line,killer,victim,level,0))).toList());
        head.setItemMeta(meta);e.getDrops().add(head);
    }
    private void give(Player p,ItemStack item,int count){while(count>0){ItemStack stack=item.clone();int n=Math.min(count,stack.getMaxStackSize());stack.setAmount(n);p.getInventory().addItem(stack).values().forEach(i->p.getWorld().dropItemNaturally(p.getLocation(),i));count-=n;}}
    @Override public boolean onCommand(CommandSender s,Command cmd,String label,String[] a){if(s instanceof Player p&&!p.isOp()){msg(s,"denied");return true;}if(a.length==0){msg(s,"usage");return true;}try{switch(a[0].toLowerCase(Locale.ROOT)){case "reload"->{reloadConfig();mergeNewDefaults();msg(s,"saved");}case "list"->msg(s,"list");case "lore"->{if(!(s instanceof Player p))throw new IllegalArgumentException();ItemStack i=p.getInventory().getItemInMainHand();if(i.getType().isAir()||(!IDS.stream().anyMatch(id->num(i,"enchant_"+id,0)>0)&&num(i,"shield",0)==0))throw new IllegalArgumentException();refresh(i,i.getItemMeta());p.getInventory().setItemInMainHand(i);msg(s,"saved");}case "give"->{if(a.length!=5)throw new IllegalArgumentException();Player p=Bukkit.getPlayerExact(a[1]);String id=a[2].toLowerCase(Locale.ROOT);int n=Integer.parseInt(a[3]),count=Integer.parseInt(a[4]);if(p==null||!IDS.contains(id)||n<1||n>max(id)||count<1||count>2304)throw new IllegalArgumentException();double x=getConfig().getDouble("book.success"),y=getConfig().getDouble("book.failure"),z=getConfig().getDouble("book.destroy");if(!valid(x,y,z))throw new IllegalArgumentException();give(p,book(id,n,x,y,z),count);msg(s,"given");}case "pergamino"->{if(a.length==4&&a[1].equalsIgnoreCase("give")){Player p=Bukkit.getPlayerExact(a[2]);int count=Integer.parseInt(a[3]);if(p==null||count<1||count>2304)throw new IllegalArgumentException();give(p,scroll(),count);msg(s,"given");}else if(a.length==2&&a[1].equalsIgnoreCase("remove")&&s instanceof Player p){ItemStack i=p.getInventory().getItemInMainHand();if(num(i,"shield",0)==0)throw new IllegalArgumentException();ItemMeta m=i.getItemMeta();m.getPersistentDataContainer().remove(key("shield"));refresh(i,m);msg(s,"saved");}else throw new IllegalArgumentException();}case "porcentajes","exito","fallo","destruccion","reset"->{if(!(s instanceof Player p)){msg(s,"hand");return true;}ItemStack i=p.getInventory().getItemInMainHand();if(!str(i,"kind").equals("book")){msg(s,"hand");return true;}double x=prob(i,"success"),y=prob(i,"failure"),z=prob(i,"destroy");switch(a[0].toLowerCase(Locale.ROOT)){case "reset"->{x=100;y=0;z=0;}case "porcentajes"->{if(a.length!=4)throw new IllegalArgumentException();x=Double.parseDouble(a[1]);y=Double.parseDouble(a[2]);z=Double.parseDouble(a[3]);}case "exito"->{if(a.length!=2)throw new IllegalArgumentException();x=Double.parseDouble(a[1]);y=100-x-z;}case "fallo"->{if(a.length!=2)throw new IllegalArgumentException();y=Double.parseDouble(a[1]);x=100-y-z;}case "destruccion"->{if(a.length!=2)throw new IllegalArgumentException();z=Double.parseDouble(a[1]);x=100-y-z;}}if(!valid(x,y,z))throw new IllegalArgumentException();ItemStack updated=book(str(i,"id"),num(i,"level",1),x,y,z);updated.setAmount(i.getAmount());p.getInventory().setItemInMainHand(updated);msg(s,"saved");}default->msg(s,"usage");}}catch(IllegalArgumentException ex){msg(s,"invalid");}return true;}
    @Override public List<String> onTabComplete(CommandSender s,Command c,String alias,String[] a){if(s instanceof Player p&&!p.isOp())return List.of();List<String> v=List.of();if(a.length==1)v=List.of("give","pergamino","porcentajes","exito","fallo","destruccion","reset","reload","list","lore");else if(a[0].equalsIgnoreCase("give")){if(a.length==2)v=Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();if(a.length==3)v=IDS;if(a.length==4&&IDS.contains(a[2]))v=max(a[2])==4?List.of("1","2","3","4"):List.of("1","2","3");if(a.length==5)v=List.of("1","5","10");}else if(a[0].equalsIgnoreCase("pergamino")){if(a.length==2)v=List.of("give","remove");if(a.length==3&&a[1].equals("give"))v=Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();if(a.length==4&&a[1].equals("give"))v=List.of("1","5","10");}else if(a.length>1)v=List.of("0","5","20","25","50","75","100");String prefix=a[a.length-1].toLowerCase(Locale.ROOT);return v.stream().filter(x->x.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();}
}
