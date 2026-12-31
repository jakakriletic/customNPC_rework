 // One short shift at most per four Minecraft days. Use the monotonic world
 // clock for the cooldown so /time set cannot grant another shift.
 function frostholtShift(npc, now) {
  if (now < (W.frostCheck || 0)) { return; }
  W.frostCheck = now + 200;
  var w = npc.getWorld(), data = w.getStoreddata(), key = 'fh last timber shift';
  var last = data.has(key) ? Number(data.get(key)) : now - 2400;
  if (!isFinite(last) || last > now) { last = now - 2400; }
  var hour = dayTime(w), due = now - last >= 96000 && hour >= 500 && hour < 8000;
  var cutting = due || now - last < 2400;
  if (W.frostCutting === cutting) { return; }
  // With no construction queued, reserve hands wait at the storehouse.
  var jobs = cutting ? 'wood 1 build 1' : 'wood 0 build 2';
  var reply = run(npc, 'rwvillage frostholt thralls herd 1 farm 1 mine 0 ' + jobs);
  if (reply.indexOf('fixed:') < 0) { return; }
  W.frostCutting = cutting;
  data.put(key, String(due ? now : last));
 }
