// Optional browser-independent tests. Run with Node 22.12+ from backend.
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {rangePath} from '../../main/resources/static/js/charger-plan.js';
const leg = (distanceKm,...xs)=>({distanceKm,geometry:xs.map(longitude=>({latitude:27,longitude}))});
const distance = (a,b)=>Math.abs(a[1]-b[1]);
const legs = [leg(100,0,1,1,2),leg(200,2,4,6)];
test('range crosses a planned charge site without adding battery',()=>{
 const r=rangePath(legs,150,distance);
 assert.equal(r.limit,true);
 assert.deepEqual(r.points.at(-1),[27,3]);
});
test('exact budget and above both end at destination',()=>{
 for(const km of [300,310]){
  const r=rangePath(legs,km,distance);
  assert.equal(r.limit,false);
  assert.deepEqual(r.points.at(-1),[27,6]);
 }
});
test('zero range ends at origin even with repeated geometry points',()=>{
 assert.deepEqual(rangePath([leg(90,0,0,1)],0,distance).points.at(-1),[27,0]);
});
test('use the selected stop as a new origin',()=>{
 assert.deepEqual(rangePath(legs.slice(1),100,distance).points,[[27,2],[27,4]]);
});