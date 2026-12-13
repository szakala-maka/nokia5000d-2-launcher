package org.retro.nokia;

import android.text.InputType;
import java.math.*;

final class Converter {
    private final Ui ui;
    Converter(Ui ui) { this.ui=ui; }
    void open() {
        ui.menu("Converter",()->{
            units("Temperature","Celsius|Fahrenheit|Kelvin",1,5.0/9,1);
            units("Length","Metres|Centimetres|Kilometres|Feet|Inches|Miles|Yards",1,.01,1000,.3048,.0254,1609.344,.9144);
            units("Weight","Kilograms|Grams|Pounds|Ounces|Stones",1,.001,.45359237,.028349523125,6.35029318);
            units("Speed","km/h|mph|m/s|Knots",1,1.609344,3.6,1.852);
            units("Volume","Litres|Millilitres|US gallons|UK gallons|US pints",1,.001,3.785411784,4.54609,.473176473);
            units("Area","Square metres|Hectares|Acres|Square feet",1,10000,4046.8564224,.09290304);
        });
    }
    private void units(String title,String labels,double... factors) {
        String[] names=labels.split("[|]");
        double[] shifts=title.equals("Temperature")?new double[]{0,32,273.15}:new double[names.length];
        ui.item(title,()->ui.menu(title,()->{
            for (int i=0;i<names.length;i++) {
                int from=i;
                ui.item(names[i],()->ui.edit(names[from],"",InputType.TYPE_CLASS_NUMBER|
                    InputType.TYPE_NUMBER_FLAG_SIGNED|InputType.TYPE_NUMBER_FLAG_DECIMAL,s->{
                    try {
                        double base=(Double.parseDouble(s.trim().replace(',','.'))-shifts[from])*factors[from];
                        if (!Double.isFinite(base*100000)) throw new NumberFormatException();
                        ui.menu(title,()->{
                            for (int j=0;j<names.length;j++) {
                                String value=BigDecimal.valueOf(base/factors[j]+shifts[j]).setScale(7,RoundingMode.HALF_UP)
                                    .stripTrailingZeros().toPlainString();
                                ui.item(names[j],value,ui::back);
                            }
                        });
                    } catch (NumberFormatException e) { ui.note("Invalid number"); }
                }));
            }
        }));
    }
}
