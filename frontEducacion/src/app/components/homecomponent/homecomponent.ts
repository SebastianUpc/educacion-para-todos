import { Component } from '@angular/core';
import { Menucomponent } from '../menucomponent/menucomponent';
import { Tipcomponent } from '../tipcomponent/tipcomponent';

@Component({
  selector: 'app-homecomponent',
  imports: [Menucomponent, Tipcomponent],
  templateUrl: './homecomponent.html',
  styleUrl: './homecomponent.css',
})
export class Homecomponent {}
